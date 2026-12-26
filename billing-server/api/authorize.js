import { flw, json, load, settle, subscriberId } from '../lib/core.js';

// Completes a PIN, OTP or address check for the subscriber's own charge.
export async function POST(request) {
  const id = subscriberId(request);
  const { reference, authorization } = await request.json().catch(() => ({}));
  const ref = id && (await load(`ref:${reference}`));
  if (!ref || ref.id !== id) return json({ error: 'Payment not found.' }, 404);
  if (!['pin', 'otp', 'avs'].includes(authorization?.type)) return json({ error: 'Unsupported check.' }, 400);
  try {
    const charge = await flw(`/charges/${encodeURIComponent(ref.chargeId)}`, { method: 'PUT', body: { authorization } });
    if (charge.status !== 'pending') await settle(reference);
    return json({ reference, status: charge.status, next: charge.next_action || null });
  } catch (e) {
    return json({ error: e.message }, 502);
  }
}
