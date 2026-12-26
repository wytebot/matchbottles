import { json, load, publicStatus, save, setDue, subscriberId } from '../lib/core.js';

export async function POST(request) {
  const id = subscriberId(request);
  const sub = id && (await load(`sub:${id}`));
  if (!sub) return json({ error: 'No subscription found.' }, 404);
  Object.assign(sub, { autoRenew: false, cancelled: true });
  await save(`sub:${id}`, sub);
  await setDue(id, null);
  return json(publicStatus(sub));
}
