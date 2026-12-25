import { AMOUNT, CURRENCY, json } from '../lib/core.js';

// The encryption key is used in the app so raw card data never reaches this server.
export const GET = () => json({ key: process.env.FLW_ENCRYPTION_KEY, amount: AMOUNT, currency: CURRENCY });
