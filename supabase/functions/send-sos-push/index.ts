import 'jsr:@supabase/functions-js/edge-runtime.d.ts';
import { createClient } from 'npm:@supabase/supabase-js@2';
import { JWT } from 'npm:google-auth-library@9';

interface AlertRecord {
  id: string;
  patient_id: string;
  type: string;
  title: string;
  description: string;
  time_label: string;
  latitude?: number | null;
  longitude?: number | null;
}

interface WebhookPayload {
  type: 'INSERT' | 'UPDATE' | 'DELETE';
  table: string;
  schema: string;
  record: AlertRecord | null;
}

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

const timingSafeEqual = (a: string, b: string): boolean => {
  const enc = new TextEncoder();
  const aBytes = enc.encode(a);
  const bBytes = enc.encode(b);
  const maxLen = Math.max(aBytes.length, bBytes.length);
  let diff = aBytes.length ^ bBytes.length;
  for (let i = 0; i < maxLen; i++) {
    diff |= (aBytes[i] ?? 0) ^ (bBytes[i] ?? 0);
  }
  return diff === 0;
};

const getAccessToken = (account: ServiceAccount): Promise<string> =>
  new Promise((resolve, reject) => {
    const client = new JWT({
      email: account.client_email,
      key: account.private_key,
      scopes: ['https://www.googleapis.com/auth/firebase.messaging'],
    });
    client.authorize((err, tokens) => {
      if (err || !tokens?.access_token) {
        reject(err ?? new Error('Missing FCM OAuth2 access token'));
        return;
      }
      resolve(tokens.access_token);
    });
  });

const jsonResponse = (body: unknown, status = 200): Response =>
  new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });

Deno.serve(async (req: Request) => {
  if (req.method !== 'POST') {
    return jsonResponse({ error: 'Method not allowed' }, 405);
  }

  const expectedSecret = Deno.env.get('SOS_WEBHOOK_SECRET');
  if (!expectedSecret) {
    return jsonResponse({ skipped: true, reason: 'SOS_WEBHOOK_SECRET not configured' });
  }

  const providedSecret = req.headers.get('x-webhook-secret') ?? '';
  if (!timingSafeEqual(providedSecret, expectedSecret)) {
    return jsonResponse({ error: 'Unauthorized' }, 401);
  }

  const serviceAccountJson = Deno.env.get('FCM_SERVICE_ACCOUNT_JSON');
  if (!serviceAccountJson) {
    return jsonResponse({ skipped: true, reason: 'FCM_SERVICE_ACCOUNT_JSON not configured' });
  }

  let payload: WebhookPayload;
  try {
    payload = (await req.json()) as WebhookPayload;
  } catch {
    return jsonResponse({ error: 'Invalid JSON payload' }, 400);
  }

  if (
    payload.type !== 'INSERT' ||
    payload.table !== 'alerts' ||
    (payload.record?.type !== 'SOS' &&
      payload.record?.type !== 'MISSED_DOSE' &&
      payload.record?.type !== 'BP_CRISIS') ||
    typeof payload.record?.id !== 'string' ||
    typeof payload.record?.patient_id !== 'string'
  ) {
    return jsonResponse({ skipped: true, reason: 'Non-push alert event' });
  }

  let serviceAccount: ServiceAccount;
  try {
    serviceAccount = JSON.parse(serviceAccountJson) as ServiceAccount;
  } catch {
    return jsonResponse({ error: 'Invalid FCM_SERVICE_ACCOUNT_JSON configuration' }, 500);
  }

  const supabase = createClient(
    Deno.env.get('SUPABASE_URL')!,
    Deno.env.get('SUPABASE_SERVICE_ROLE_KEY')!,
  );

  const { data: verifiedAlert, error: alertError } = await supabase
    .from('alerts')
    .select('id, patient_id, type, title, description, time_label, latitude, longitude')
    .eq('id', payload.record.id)
    .eq('patient_id', payload.record.patient_id)
    .eq('resolved', false)
    .in('type', ['SOS', 'MISSED_DOSE', 'BP_CRISIS'])
    .single();

  if (alertError || !verifiedAlert) {
    return jsonResponse({ skipped: true, reason: 'Unverified alert record' });
  }

  const { data: patient, error: patientError } = await supabase
    .from('patients')
    .select('id, name, caregiver_id')
    .eq('id', verifiedAlert.patient_id)
    .single();

  if (patientError || !patient) {
    return jsonResponse({ skipped: true, reason: 'Patient not found' });
  }

  const { data: caregiver, error: caregiverError } = await supabase
    .from('user_profiles')
    .select('id, profile_type, fcm_token')
    .eq('id', patient.caregiver_id)
    .single();

  if (caregiverError || !caregiver) {
    return jsonResponse({ skipped: true, reason: 'Caregiver profile not found' });
  }

  if (caregiver.profile_type !== 'CAREGIVER' || !caregiver.fcm_token) {
    return jsonResponse({ skipped: true, reason: 'No target caregiver FCM token' });
  }

  const accessToken = await getAccessToken(serviceAccount);

  const fcmRes = await fetch(
    `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${accessToken}`,
      },
      body: JSON.stringify({
        message: {
          fid: caregiver.fcm_token,
          android: {
            priority: 'HIGH',
            ttl: '1800s',
          },
          data: {
            type: verifiedAlert.type,
            alert_id: String(verifiedAlert.id),
            patient_id: String(patient.id),
            patient_name: String(patient.name ?? ''),
            title: String(verifiedAlert.title ?? ''),
            description: String(verifiedAlert.description ?? '').slice(0, 1500),
            time_label: String(verifiedAlert.time_label ?? ''),
            ...(verifiedAlert.latitude != null && verifiedAlert.longitude != null
              ? {
                  latitude: String(verifiedAlert.latitude),
                  longitude: String(verifiedAlert.longitude),
                }
              : {}),
          },
        },
      }),
    },
  );

  const fcmBody = await fcmRes.json().catch(() => null);
  if (!fcmRes.ok) {
    const details = fcmBody?.error?.details;
    const errorMsg = String(fcmBody?.error?.message ?? '').toLowerCase();
    const isUnregistered =
      fcmBody?.error?.status === 'UNREGISTERED' ||
      (Array.isArray(details) &&
        details.some((d: { errorCode?: string }) => d?.errorCode === 'UNREGISTERED'));
    const isInvalidTokenArgument =
      fcmBody?.error?.status === 'INVALID_ARGUMENT' &&
      (errorMsg.includes('registration token') || errorMsg.includes('fid'));

    if (isUnregistered || isInvalidTokenArgument) {
      await supabase
        .from('user_profiles')
        .update({ fcm_token: null })
        .eq('id', caregiver.id);
    }
    return jsonResponse({ error: fcmBody ?? { status: fcmRes.status } }, fcmRes.status);
  }

  return jsonResponse({ ok: true, result: fcmBody });
});
