import { AMOUNT, CURRENCY, flw, hit, isPro, json, load, newReference, save, settle, sha, subscriberId } from '../lib/core.js';

export async function POST(request) {
  const id = subscriberId(request);
  if (!id) return json({ error: 'Open this page from the Match Bottles app.' }, 401);

  // Public card forms attract card testing, so attempts are limited.
  const ip = request.headers.get('x-real-ip') || 'unknown';
  for (const key of [id, sha(ip)]) {
    if ((await hit(key)) > 5) return json({ error: 'Too many attempts. Try again in an hour.' }, 429);
  }

  try {
    const { email, first, last, card } = await request.json();
    const fields = ['encrypted_card_number', 'encrypted_expiry_month', 'encrypted_expiry_year', 'encrypted_cvv', 'nonce'];
    if (!/^\S+@\S+\.\S+$/.test(email || '') || !first || !last || !fields.every((f) => typeof card?.[f] === 'string'))
      return json({ error: 'Fill in every field.' }, 400);

    let sub = (await load(`sub:${id}`)) || { settled: [] };
    if (sub.pending) sub = (await settle(sub.pending)) || sub;
    // Never start a second charge while a recent one may still go through.
    if (sub.pending && Date.now() - (sub.pendingAt || 0) < 10 * 60_000)
      return json({ error: 'Your last payment is still processing. Try again in 10 minutes.' }, 409);
    if (isPro(sub) && sub.autoRenew) return json({ error: 'Pro is already active.' }, 409);

    const emailKey = `cust:${sha(email.toLowerCase())}`;
    let customerId = (await load(emailKey))?.id;
    if (!customerId) {
      customerId = (await flw('/customers', { method: 'POST', body: { email, name: { first, last } } })).id;
      await save(emailKey, { id: customerId });
    }
    const method = await flw('/payment-methods', {
      method: 'POST',
      body: { type: 'card', card: Object.fromEntries(fields.map((f) => [f, card[f]])) },
    });

    const reference = newReference();
    Object.assign(sub, { customerId, paymentMethodId: method.id, cancelled: false, pending: reference });
    await save(`sub:${id}`, sub);
    const charge = await flw('/charges', {
      method: 'POST',
      idempotencyKey: reference,
      body: {
        reference, amount: AMOUNT, currency: CURRENCY,
        customer_id: customerId, payment_method_id: method.id,
        redirect_url: `${process.env.PUBLIC_URL}/checkout.html?ref=${reference}`,
      },
    });
    await save(`ref:${reference}`, { id, chargeId: charge.id, amount: AMOUNT });
    await save(`sub:${id}`, { pendingAt: Date.now() });
    if (charge.status === 'succeeded') await settle(reference);
    return json({ reference, status: charge.status, next: charge.next_action || null });
  } catch (e) {
    return json({ error: e.message }, 502);
  }
}
