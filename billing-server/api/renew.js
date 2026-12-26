import { AMOUNT, CURRENCY, dueIds, flw, json, load, newReference, save, setDue, settle } from '../lib/core.js';

export const maxDuration = 60;
const DAY = 864e5;

async function renew(id) {
  let sub = await load(`sub:${id}`);
  if (!sub?.autoRenew) return setDue(id, null);
  if (sub.pending) {
    sub = await settle(sub.pending);
    // Still unresolved: never start a second charge on top of it.
    if (sub.pending) return setDue(id, Date.now() + DAY);
    if (sub.paidUntil > Date.now()) return;
  }
  if ((sub.failures || 0) >= 3) {
    sub.autoRenew = false;
    await save(`sub:${id}`, sub);
    return setDue(id, null);
  }
  // Same period and attempt give the same reference, so a rerun can't double-charge.
  const reference = newReference(`${id}:${sub.paidUntil}:${sub.failures || 0}`);
  sub.failures = (sub.failures || 0) + 1;
  await setDue(id, Date.now() + DAY);
  await save(`sub:${id}`, sub);
  const charge = await flw('/charges', {
    method: 'POST',
    idempotencyKey: reference,
    body: {
      reference, amount: AMOUNT, currency: CURRENCY, recurring: true,
      customer_id: sub.customerId, payment_method_id: sub.paymentMethodId,
      redirect_url: `${process.env.PUBLIC_URL}/checkout.html?ref=${reference}`,
    },
  });
  await save(`ref:${reference}`, { id, chargeId: charge.id, amount: AMOUNT });
  sub.pending = reference;
  await save(`sub:${id}`, sub);
  await settle(reference);
}

export async function GET(request) {
  const secret = process.env.CRON_SECRET;
  if (!secret || request.headers.get('authorization') !== `Bearer ${secret}`) return json({ error: 'Unauthorized' }, 401);
  const ids = await dueIds(25);
  let failed = 0;
  for (const id of ids) {
    try { await renew(id); } catch (e) { failed++; console.error('Renewal failed', id.slice(0, 8), e.message); }
  }
  return json({ processed: ids.length, failed });
}
