/**
 * draws.test.mjs (Rayner)
 *
 * Purpose: Tests draws.mjs on the local Firestore emulator, never the production project (skipped
 * unless FIRESTORE_EMULATOR_HOST is set): a draw with 30 people, telling each once, a draw the
 * phone got to first, and a spot nobody booked in time.
 *
 * Outstanding issues: none known.
 */
import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import { test } from 'node:test';
import { initializeApp } from 'firebase-admin/app';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
import { drawIfDue, runOnce, sendResults } from './draws.mjs';
import { ticket } from './rules.mjs';

const skip = !process.env.FIRESTORE_EMULATOR_HOST && 'needs the Firestore emulator';
const HOUR = 3_600_000;
const NOW = Date.parse('2026-12-05T18:00:00Z');
const db = skip ? null : getFirestore(initializeApp({ projectId: 'demo-carbon-events' }));

const lottery = async (fields, entrants) => {
  const site = `bow-river-${randomUUID().slice(0, 8)}`;
  const ref = db.doc(`campsites/${site}/lotteries/dec-2026`);
  await ref.set({
    campsiteId: site, campsiteName: 'Bow River', ownerId: 'owner', opensAt: Timestamp.fromMillis(NOW - 100 * HOUR),
    closesAt: Timestamp.fromMillis(NOW - HOUR), winnerCount: 2, spotsFree: 0, status: 'open', entrantCount: entrants.length, stayUntil: '2026-12-20', ...fields,
  });
  const batch = db.batch();
  entrants.forEach((e, i) => batch.set(ref.collection('entrants').doc(`${site}-${i}`), { userId: `${site}-${i}`, status: 'waiting', ...e }));
  await batch.commit();
  return ref;
};
const waiting = (n) => Array.from({ length: n }, () => ({}));
const entries = async (ref) => (await ref.collection('entrants').get()).docs.map((d) => ({ id: d.id, ...d.data() }));
const inbox = async (id) => (await db.collection(`users/${id}/notifications`).get()).docs.map((d) => d.data());

test('draws a due lottery with 30 people and tells everyone once', { skip }, async () => {
  const ref = await lottery({ winnerCount: 4 }, waiting(30));
  await runOnce(db, NOW);
  const people = await entries(ref);
  const saved = (await ref.get()).data();
  const won = people.filter((p) => p.status === 'won').map((p) => p.id);
  assert.equal(won.length, 4);
  assert.equal(people.filter((p) => p.status === 'lost').length, 26);
  assert.equal(saved.status, 'drawn');
  assert.equal(saved.noticesPending, false);
  const proof = (await ref.collection('proof').doc('draw').get()).data();
  assert.equal(proof.tickets.length, 30);
  assert.deepEqual(won.map((id) => ticket(id, proof.seed)).sort(), proof.tickets.slice(0, proof.winners));

  await ref.update({ noticesPending: true });
  await runOnce(db, NOW + HOUR);
  for (const p of people) assert.deepEqual((await inbox(p.id)).map((n) => n.type), [p.status]);
});

test('leaves open lotteries and ones a phone already drew alone', { skip }, async () => {
  const later = await lottery({ closesAt: Timestamp.fromMillis(NOW + HOUR) }, waiting(3));
  const drawn = await lottery({ status: 'drawn', drawnAt: Timestamp.fromMillis(NOW - HOUR) }, [{ status: 'won', wonAt: Timestamp.fromMillis(NOW - HOUR) }, { status: 'lost' }]);
  assert.equal(await drawIfDue(db, later, NOW), false);
  assert.equal(await drawIfDue(db, drawn, NOW), false);
  assert.equal(await sendResults(db, drawn, NOW), 0);
  assert.deepEqual((await entries(drawn)).map((e) => e.status).sort(), ['lost', 'won']);
});

test('two passes at once draw a lottery only once', { skip }, async () => {
  const ref = await lottery({}, waiting(10));
  const results = await Promise.all([drawIfDue(db, ref, NOW), drawIfDue(db, ref, NOW)]);
  assert.deepEqual(results.sort(), [false, true]);
  assert.equal((await entries(ref)).filter((e) => e.status === 'won').length, 2);
});

test('a spot nobody booked in time goes to the next person', { skip }, async () => {
  const ref = await lottery({ status: 'drawn' }, [
    { status: 'won', wonAt: Timestamp.fromMillis(NOW - 49 * HOUR) },
    { status: 'won', wonAt: Timestamp.fromMillis(NOW - 49 * HOUR), checkIn: '2026-12-10', checkOut: '2026-12-12' },
    { status: 'lost' },
  ]);
  await runOnce(db, NOW);
  const [late, booked, next] = (await entries(ref)).sort((a, b) => a.id.localeCompare(b.id));
  assert.deepEqual([late.status, booked.status, next.status], ['declined', 'won', 'won']);
  assert.equal((await ref.get()).data().spotsFree, 0);
  assert.match((await inbox(late.id))[0].title, /went to someone else/);
  assert.equal((await inbox(next.id))[0].type, 'spot');
  await runOnce(db, NOW + HOUR);
  assert.equal((await inbox(next.id)).length, 1);
});
