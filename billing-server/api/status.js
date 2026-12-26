import { json, load, publicStatus, settle, subscriberId } from '../lib/core.js';

export async function GET(request) {
  const id = subscriberId(request);
  if (!id) return json({ error: 'Unauthorized' }, 401);
  let sub = await load(`sub:${id}`);
  // Covers a missed webhook.
  if (sub?.pending) sub = (await settle(sub.pending)) || sub;
  return json(publicStatus(sub));
}
