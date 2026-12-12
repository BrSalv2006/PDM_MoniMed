export interface VerifiedAlertInput {
  id: string;
  type: string;
  title?: string | null;
  description?: string | null;
  time_label?: string | null;
  latitude?: number | null;
  longitude?: number | null;
}

export interface VerifiedPatientInput {
  id: string;
  name?: string | null;
}

export const buildFcmDataPayload = (
  alert: VerifiedAlertInput,
  patient: VerifiedPatientInput,
): Record<string, string> => ({
  type: String(alert.type),
  alert_id: String(alert.id),
  patient_id: String(patient.id),
  patient_name: String(patient.name ?? ''),
  title: String(alert.title ?? ''),
  description: String(alert.description ?? '').slice(0, 1500),
  time_label: String(alert.time_label ?? ''),
  ...(alert.latitude != null && alert.longitude != null
    ? {
        latitude: String(alert.latitude),
        longitude: String(alert.longitude),
      }
    : {}),
});

interface FcmErrorDetail {
  errorCode?: string;
}

interface FcmErrorBody {
  error?: {
    status?: string;
    message?: string;
    details?: FcmErrorDetail[];
  };
}

export const isStaleTokenError = (fcmBody: FcmErrorBody | null): boolean => {
  const details = fcmBody?.error?.details;
  const errorMsg = String(fcmBody?.error?.message ?? '').toLowerCase();
  const isUnregistered =
    fcmBody?.error?.status === 'UNREGISTERED' ||
    (Array.isArray(details) && details.some((d) => d?.errorCode === 'UNREGISTERED'));
  const isInvalidTokenArgument =
    fcmBody?.error?.status === 'INVALID_ARGUMENT' &&
    (errorMsg.includes('registration token') || errorMsg.includes('fid'));
  return isUnregistered || isInvalidTokenArgument;
};
