import { createHash, randomUUID } from 'node:crypto';
import { cert, getApps, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';

const env = process.env;
export const AMOUNT = Number(env.PRO_AMOUNT || 3);
export const CURRENCY = env.PRO_CURRENCY || 'USD';
export const GRACE = 3 * 864e5; // keeps Pro on while a renewal is retried

export const json = (body, status = 200) => Response.json(body, { status });
export const sha = (s) => createHash('sha256').update(s).digest('hex');
export const newReference = (seed) => 'CR' + sha(seed || randomUUID()).slice(0, 32);

function db() {
  if (!getApps().length) initializeApp({ credential: cert(JSON.parse(env.FIREBASE_SERVICE_ACCOUNT)) });
  return getFirestore();
}
// Keys look like "sub:<id>" and map to the collection "billing_sub".
const doc = (key) => {
  const [kind, id] = key.split(':');
  return db().collection(`billing_${kind}`).doc(id);
};
export const load = async (key) => (await doc(key).get()).data() || null;
// Merge keeps fields written separately, such as nextAttempt.
export const save = (key, value) => doc(key).set(value, { merge: true });

// A short lease so the webhook, status check and cron can't settle at once.
export const lock = (id) => db().runTransaction(async (tx) => {
  const ref = doc(`lock:${id}`);
  if ((await tx.get(ref)).data()?.until > Date.now()) return false;
  tx.set(ref, { until: Date.now() + 30_000 });
  return true;
});
export const unlock = (id) => doc(`lock:${id}`).delete();

// Counts attempts in a one-hour window.
export const hit = (key) => db().runTransaction(async (tx) => {
  const ref = doc(`rate:${key}`);
  let rate = (await tx.get(ref)).data();
  if (!rate || rate.until < Date.now()) rate = { count: 0, until: Date.now() + 36e5 };
  rate.count++;
  tx.set(ref, rate);
  return rate.count;
});

export const setDue = (id, time) => save(`sub:${id}`, { nextAttempt: time });
export const dueIds = async (limit) => (await db().collection('billing_sub')
  .where('nextAttempt', '<=', Date.now()).orderBy('nextAttempt').limit(limit).get()).docs.map((d) => d.id);

let cached = { token: '', until: 0 };
async function accessToken() {
  if (Date.now() < cached.until) return cached.token;
  const r = await fetch('https://idp.flutterwave.com/realms/flutterwave/protocol/openid-connect/token', {
    method: 'POST',
    body: new URLSearchParams({
      client_id: env.FLW_CLIENT_ID,
      client_secret: env.FLW_CLIENT_SECRET,
      grant_type: 'client_credentials',
    }),
  });
  const body = await r.json();
  if (!r.ok) throw new Error('Flutterwave authentication failed');
  cached = { token: body.access_token, until: Date.now() + (body.expires_in - 60) * 1000 };
  return cached.token;
}

export async function flw(path, { method = 'GET', body, idempotencyKey } = {}) {
  const headers = {
    Authorization: `Bearer ${await accessToken()}`,
    'Content-Type': 'application/json',
    'X-Trace-Id': randomUUID(),
  };
  if (method === 'POST') headers['X-Idempotency-Key'] = idempotencyKey || randomUUID();
  const r = await fetch((env.FLW_BASE_URL || 'https://developersandbox-api.flutterwave.com') + path, {
    method, headers, body: body && JSON.stringify(body),
  });
  const out = await r.json().catch(() => ({}));
  if (!r.ok) {
    console.error('Flutterwave', method, path, r.status, out.error?.type);
    throw new Error(out.error?.message || out.message || `Payment provider error ${r.status}`);
  }
  return out.data;
}

// The app's random device token identifies the subscriber; only its hash is stored.
export function subscriberId(request) {
  const token = (request.headers.get('authorization') || '').replace(/^Bearer /, '');
  return /^[a-f0-9]{64}$/.test(token) ? sha(token) : null;
}

export const isPro = (sub) =>
  !!sub?.paidUntil && Date.now() < sub.paidUntil + (sub.autoRenew ? GRACE : 0);

export const publicStatus = (sub) => ({
  pro: isPro(sub),
  paidUntil: sub?.paidUntil || 0,
  autoRenew: !!sub?.autoRenew,
  pending: !!sub?.pending,
});

function addMonth(ms) {
  const d = new Date(ms);
  const day = d.getUTCDate();
  d.setUTCDate(1);
  d.setUTCMonth(d.getUTCMonth() + 1);
  const last = new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 0)).getUTCDate();
  d.setUTCDate(Math.min(day, last));
  return d.getTime();
}

// The only place Pro is granted. Always re-reads the charge from Flutterwave.
export async function settle(reference) {
  const ref = await load(`ref:${reference}`);
  if (!ref) return null;
  if (!(await lock(ref.id))) return load(`sub:${ref.id}`);
  try {
    const sub = await load(`sub:${ref.id}`);
    if (!sub || sub.settled.includes(reference)) return sub;
    const charge = await flw(`/charges/${encodeURIComponent(ref.chargeId)}`);
    const customer = typeof charge.customer === 'string' ? charge.customer : charge.customer?.id;
    const matches = charge.reference === reference && charge.currency === CURRENCY &&
      Number(charge.amount) >= ref.amount && customer === sub.customerId;
    if (charge.status === 'succeeded' && matches) {
      sub.paidUntil = addMonth(Math.max(Date.now(), sub.paidUntil || 0));
      sub.settled = [...sub.settled, reference].slice(-24);
      // A cancellation made while this charge was in flight stays cancelled.
      if (!sub.cancelled) sub.autoRenew = true;
      sub.failures = 0;
      sub.pending = null;
      await save(`sub:${ref.id}`, sub);
      if (sub.autoRenew) await setDue(ref.id, sub.paidUntil);
    } else if (charge.status === 'failed') {
      if (sub.pending === reference) sub.pending = null;
      await save(`sub:${ref.id}`, sub);
    }
    return sub;
  } finally {
    await unlock(ref.id);
  }
}
