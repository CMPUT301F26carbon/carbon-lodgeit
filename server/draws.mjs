/**
 * draws.mjs (Rayner)
 *
 * Purpose: One pass over the lotteries in Firestore: draws those that are due, finishes telling
 * people their result, takes back spots nobody booked in time and offers them to the next person.
 * Owners' phones still do the same; whichever comes first does it, and the other finds it done.
 *
 * Outstanding issues: every pass reads each open and drawn lottery once, which counts towards
 * Firestore's free daily reads.
 */
import { randomBytes } from 'node:crypto';
import { Timestamp } from 'firebase-admin/firestore';
import { hasNightsLeft, isDrawDue, nextInLine, notice, overdue, pickWinners, proofOf, REPLY_HOURS } from './rules.mjs';

/** Notices saved in one write. */
const PER_WRITE = 400;

const toLottery = (doc) => {
  const d = doc.data();
  return { ...d, ref: doc.ref, key: doc.id, closesAt: d.closesAt?.toMillis() ?? Infinity, drawnAt: d.drawnAt?.toMillis() };
};

const toEntry = (doc) => ({ ...doc.data(), id: doc.id, wonAt: doc.data().wonAt?.toMillis() });

const newSeed = () => randomBytes(32).toString('hex');

const inbox = (db, userId) => db.collection('users').doc(userId).collection('notifications');

const noticeDoc = (lottery, text, now) => ({
  ...text, campsiteId: lottery.campsiteId, lotteryId: lottery.key, createdAt: Timestamp.fromMillis(now), read: false,
});

/** Draws the lottery at [ref] if it is due, and saves a proof without names, so the result can be checked. Returns whether it did. */
export async function drawIfDue(db, ref, now, seed = newSeed()) {
  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    if (!doc.exists) return false;
    const lottery = toLottery(doc);
    if (!isDrawDue(lottery, now)) return false;
    const entrants = await t.get(ref.collection('entrants'));
    const ids = entrants.docs.map((e) => e.id);
    const winners = new Set(pickWinners(ids, lottery.winnerCount, seed));
    const at = Timestamp.fromMillis(now);
    entrants.docs.forEach((e) => t.update(e.ref, winners.has(e.id) ? { status: 'won', wonAt: at } : { status: 'lost' }));
    t.update(ref, { status: 'drawn', drawnAt: at, noticesPending: true });
    t.set(ref.collection('proof').doc('draw'), { ...proofOf(ids, lottery.winnerCount, seed), drawnAt: at });
    return true;
  });
}

/** Tells everyone the result of the lottery at [ref], with the same notice IDs as the app, so nobody is told twice. */
export async function sendResults(db, ref, now) {
  const lottery = toLottery(await ref.get());
  if (lottery.status !== 'drawn' || lottery.noticesPending !== true) return 0;
  const people = (await ref.collection('entrants').where('status', 'in', ['won', 'lost']).get()).docs.map(toEntry);
  const id = `draw-${lottery.campsiteId}-${lottery.key}`;
  const known = people.length === 0 ? [] : await db.getAll(...people.map((p) => inbox(db, p.id).doc(id)));
  const untold = people.filter((_, i) => !known[i].exists);
  for (let i = 0; i < untold.length; i += PER_WRITE) {
    const batch = db.batch();
    untold.slice(i, i + PER_WRITE).forEach((p) => batch.set(inbox(db, p.id).doc(id), noticeDoc(lottery, notice[p.status](lottery), lottery.drawnAt ?? now)));
    await batch.commit();
  }
  await ref.update({ noticesPending: false });
  return untold.length;
}

/** Takes back spots of the lottery at [ref] nobody booked in time and offers every free spot to the next person. Returns both counts. */
export async function moveSpots(db, ref, now, seed = newSeed()) {
  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    if (!doc.exists) return { expired: 0, offered: 0 };
    const lottery = toLottery(doc);
    if (lottery.status !== 'drawn' || !hasNightsLeft(lottery, now)) return { expired: 0, offered: 0 };
    const entries = (await t.get(ref.collection('entrants'))).docs.map(toEntry);
    const late = overdue(entries, now);
    const lateIds = new Set(late.map((e) => e.id));
    const free = (lottery.spotsFree ?? 0) + late.length;
    const after = entries.map((e) => (lateIds.has(e.id) ? { ...e, status: 'declined' } : e));
    const next = nextInLine({ ...lottery, spotsFree: free }, after, now, seed);
    if (late.length === 0 && next.length === 0) return { expired: 0, offered: 0 };
    const at = Timestamp.fromMillis(now);
    const entrant = (id) => ref.collection('entrants').doc(id);
    late.forEach((e) => {
      t.update(entrant(e.id), { status: 'declined', endedAt: at, note: `Didn't book within ${REPLY_HOURS} hours` });
      t.set(inbox(db, e.id).doc(), noticeDoc(lottery, notice.expired(lottery), now));
    });
    next.forEach((id) => {
      t.update(entrant(id), { status: 'won', wonAt: at });
      t.set(inbox(db, id).doc(), noticeDoc(lottery, notice.spot(lottery), now));
    });
    t.update(ref, { spotsFree: free - next.length });
    return { expired: late.length, offered: next.length };
  });
}

/** One pass over every lottery at [now]. A lottery that fails is counted and the rest carry on; only its error code is printed, because the log is public. Returns what was done. */
export async function runOnce(db, now) {
  const done = { drawn: 0, told: 0, expired: 0, offered: 0, failed: 0 };
  const attempt = async (work) => {
    try {
      await work();
    } catch (e) {
      done.failed++;
      console.error(`A lottery failed with code ${e.code ?? e.name}.`);
    }
  };
  const open = await db.collectionGroup('lotteries').where('status', '==', 'open').get();
  for (const lottery of open.docs.map(toLottery).filter((l) => isDrawDue(l, now))) {
    await attempt(async () => { if (await drawIfDue(db, lottery.ref, now)) done.drawn++; });
  }
  const drawn = await db.collectionGroup('lotteries').where('status', '==', 'drawn').get();
  for (const lottery of drawn.docs.map(toLottery)) {
    await attempt(async () => {
      if (lottery.noticesPending === true) done.told += await sendResults(db, lottery.ref, now);
      if (!hasNightsLeft(lottery, now)) return;
      const moved = await moveSpots(db, lottery.ref, now);
      done.expired += moved.expired;
      done.offered += moved.offered;
    });
  }
  return done;
}
