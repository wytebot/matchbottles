import { createHmac, timingSafeEqual } from 'node:crypto';
import { json, settle } from '../lib/core.js';

export async function POST(request) {
  const raw = await request.text();
  const secret = process.env.FLW_SECRET_HASH;
  if (!secret) return json({ error: 'Not configured' }, 500);
  const expected = Buffer.from(createHmac('sha256', secret).update(raw).digest('base64'));
  const given = Buffer.from(request.headers.get('flutterwave-signature') || '');
  if (given.length !== expected.length || !timingSafeEqual(given, expected))
    return json({ error: 'Bad signature' }, 401);

  const event = JSON.parse(raw);
  if (event.type === 'charge.completed' && event.data?.reference) await settle(event.data.reference);
  return json({ received: true });
}
