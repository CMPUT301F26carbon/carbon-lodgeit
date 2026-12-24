/**
 * run.mjs (Rayner)
 *
 * Purpose: Runs one pass of the draw server and says what it did. The Firebase key comes from the
 * FIREBASE_SERVICE_ACCOUNT environment variable and is never printed.
 *
 * Outstanding issues: none known.
 */
import { cert, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { runOnce } from './draws.mjs';

const readKey = () => {
  try {
    return JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT ?? '');
  } catch {
    console.error('FIREBASE_SERVICE_ACCOUNT is missing or is not the JSON key file.');
    process.exit(1);
  }
};

initializeApp({ credential: cert(readKey()) });
const done = await runOnce(getFirestore(), Date.now());
console.log(`Drawn ${done.drawn}, results sent ${done.told}, spots taken back ${done.expired}, spots offered ${done.offered}, failed ${done.failed}.`);
if (done.failed > 0) process.exitCode = 1;
