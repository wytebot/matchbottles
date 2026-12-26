import { json, publicStatus, settle } from '../lib/core.js';

// Used after the bank's 3-D Secure page. settle() trusts only Flutterwave, so this can be public.
export async function GET(request) {
  const reference = new URL(request.url).searchParams.get('ref') || '';
  const sub = /^CR[a-f0-9]{32}$/.test(reference) ? await settle(reference) : null;
  if (!sub) return json({ error: 'Payment not found.' }, 404);
  const { pro, pending } = publicStatus(sub);
  return json({ pro, pending, succeeded: sub.settled.includes(reference) });
}
