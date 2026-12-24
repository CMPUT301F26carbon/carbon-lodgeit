/**
 * rules.mjs (Rayner)
 *
 * Purpose: The lottery's rules without a database: who wins, who ran out of time to book, who is
 * offered a spot next, and what each person is told. The times and wording match LotteryRules.kt
 * in the app.
 *
 * Outstanding issues: a change to LotteryRules.kt has to be made here too.
 */
import { createHash } from 'node:crypto';

/** How long a winner has to book, as in the app. */
export const REPLY_HOURS = 48;

/** Stay dates are days at the campsite, so "today" is read on this clock. */
export const TIME_ZONE = 'America/Edmonton';

const sha256 = (text) => createHash('sha256').update(text, 'utf8').digest('hex');

/** The day at [now] (epoch ms) as an ISO day, like the app's stay dates. */
export const isoDay = (now) => new Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE }).format(new Date(now));

/** Whether [lottery] has closed but hasn't been drawn at [now]. */
export const isDrawDue = (lottery, now) => lottery.status === 'open' && now >= lottery.closesAt;

/** Whether a spot given back at [now] could still be used. */
export const hasNightsLeft = (lottery, now) => !lottery.stayUntil || isoDay(now) < lottery.stayUntil;

/** Someone's ticket: the start of the SHA-256 of "seed:id". It says nothing about who they are, and they can work out their own. */
export const ticket = (id, seed) => sha256(`${seed}:${id}`).slice(0, 16);

/** Everyone in [ids] by ticket, lowest first, so each has the same chance of any place. */
export const order = (ids, seed) =>
  [...new Set(ids)].map((id) => [ticket(id, seed), id]).sort((a, b) => (a[0] < b[0] ? -1 : 1)).map(([, id]) => id);

/** The [count] people [seed] picks from [ids]. */
export const pickWinners = (ids, count, seed) => order(ids, seed).slice(0, Math.max(0, count));

/** What anyone can check a draw with: the seed, how many win, and every ticket in order. The first [winners] tickets won. */
export const proofOf = (ids, winners, seed) => ({ seed, winners: Math.max(0, winners), tickets: order(ids, seed).map((id) => ticket(id, seed)) });

/** Winners among [entries] who haven't booked within [REPLY_HOURS] of winning. */
export const overdue = (entries, now) =>
  entries.filter((e) => e.status === 'won' && !(e.checkIn && e.checkOut) && e.wonAt && now >= e.wonAt + REPLY_HOURS * 3_600_000);

/** People to offer [lottery]'s free spots to, in the order [seed] puts those not selected. */
export const nextInLine = (lottery, entries, now, seed) => {
  if (!hasNightsLeft(lottery, now)) return [];
  const active = entries.filter((e) => e.status === 'won').length;
  const open = Math.min(lottery.spotsFree ?? 0, Math.max(0, lottery.winnerCount - active));
  return pickWinners(entries.filter((e) => e.status === 'lost').map((e) => e.id), open, seed);
};

/** What someone is told, by the kind of news. */
export const notice = {
  won: (lottery) => ({
    type: 'won', title: `You won ${lottery.campsiteName}!`,
    body: `You were drawn in the lottery. Open My Lotteries and book your nights within ${REPLY_HOURS} hours, or the spot goes to someone else.`,
  }),
  lost: (lottery) => ({
    type: 'lost', title: `${lottery.campsiteName} results`,
    body: 'Not selected this time. Thanks for entering, and good luck next time.',
  }),
  expired: (lottery) => ({
    type: 'lost', title: `Your spot at ${lottery.campsiteName} went to someone else`,
    body: `You didn't book your nights within ${REPLY_HOURS} hours of being selected, so the spot was offered to the next person.`,
  }),
  spot: (lottery) => ({
    type: 'spot', title: `A spot opened at ${lottery.campsiteName}!`,
    body: `A winner gave their spot back and you were drawn next. Open My Lotteries and book your nights within ${REPLY_HOURS} hours.`,
  }),
};
