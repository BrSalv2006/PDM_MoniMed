import { buildFcmDataPayload, isStaleTokenError } from './helpers.ts';

const assertEquals = (actual: unknown, expected: unknown) => {
  const a = JSON.stringify(actual);
  const e = JSON.stringify(expected);
  if (a !== e) {
    throw new Error(`Expected ${e}, got ${a}`);
  }
};

Deno.test('buildFcmDataPayload truncates description and includes coordinates only when both present', () => {
  const payloadWithCoords = buildFcmDataPayload(
    {
      id: 'alert-1',
      type: 'SOS',
      title: 'SOS',
      description: 'x'.repeat(2000),
      time_label: '10:00',
      latitude: 40.2779,
      longitude: -7.5091,
    },
    { id: 'pat-1', name: 'D. Rosa' },
  );
  assertEquals(payloadWithCoords.description.length, 1500);
  assertEquals(payloadWithCoords.latitude, '40.2779');
  assertEquals(payloadWithCoords.longitude, '-7.5091');

  const payloadWithoutCoords = buildFcmDataPayload(
    { id: 'alert-2', type: 'MISSED_DOSE', title: null, description: null, time_label: null, latitude: 40.2, longitude: null },
    { id: 'pat-2', name: null },
  );
  assertEquals(payloadWithoutCoords.patient_name, '');
  assertEquals(payloadWithoutCoords.title, '');
  assertEquals('latitude' in payloadWithoutCoords, false);
});

Deno.test('isStaleTokenError clears only UNREGISTERED or token-specific INVALID_ARGUMENT', () => {
  assertEquals(isStaleTokenError({ error: { status: 'UNREGISTERED' } }), true);
  assertEquals(
    isStaleTokenError({ error: { status: 'INVALID_ARGUMENT', message: 'The registration token is not a valid FCM registration token' } }),
    true,
  );
  assertEquals(
    isStaleTokenError({ error: { status: 'INVALID_ARGUMENT', message: 'Message data payload exceeds 4096 bytes' } }),
    false,
  );
  assertEquals(isStaleTokenError(null), false);
});
