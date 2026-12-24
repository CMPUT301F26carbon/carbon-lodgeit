/**
 * rules.test.mjs (Rayner)
 *
 * Purpose: Unit tests for rules.mjs: fair and repeatable picks, the 48-hour deadline, the last
 * night, and who is offered a spot next.
 *
 * Outstanding issues: none known.
 */
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { hasNightsLeft, isDrawDue, isoDay, nextInLine, overdue, pickWinners, proofOf, REPLY_HOURS, ticket } from './rules.mjs';

const HOUR = 3_600_000;
const NOW = Date.parse('2026-12-05T18:00:00Z');
const people = Array.from({ length: 30 }, (_, i) => `guest-${i}`);

test('the same seed and list always give the same winners, in any list order', () => {
  const winners = pickWinners(people, 4, 'seed');
  assert.equal(new Set(winners).size, 4);
  assert.deepEqual(pickWinners([...people].reverse(), 4, 'seed'), winners);
  assert.notDeepEqual(pickWinners(people, 4, 'another seed'), winners);
});

test('everyone wins when there are enough spots, and nobody when there are none', () => {
  assert.equal(pickWinners(people, 99, 'seed').length, 30);
  assert.deepEqual(pickWinners(people, 0, 'seed'), []);
});

test('everyone has about the same chance', () => {
  const wins = new Map(people.map((p) => [p, 0]));
  for (let i = 0; i < 6000; i++) pickWinners(people, 3, `seed-${i}`).forEach((p) => wins.set(p, wins.get(p) + 1));
  wins.forEach((n, p) => assert.ok(n > 480 && n < 720, `${p} won ${n} times, about 600 expected`));
});

test('the proof has every ticket in order, names nobody, and its first tickets are the winners', () => {
  const proof = proofOf(people, 4, 'seed');
  assert.equal(proof.tickets.length, 30);
  assert.deepEqual([...proof.tickets].sort(), proof.tickets);
  assert.deepEqual(pickWinners(people, 4, 'seed').map((id) => ticket(id, 'seed')), proof.tickets.slice(0, 4));
  assert.ok(!JSON.stringify(proof).includes('guest'));
});

test('a ticket is worked out the same way as in the app', () => {
  assert.equal(ticket('maya', 'seed'), '541ea4e8c67fb9b6');
});

test('a draw is due once registration has closed, and only once', () => {
  assert.equal(isDrawDue({ status: 'open', closesAt: NOW }, NOW), true);
  assert.equal(isDrawDue({ status: 'open', closesAt: NOW + 1 }, NOW), false);
  assert.equal(isDrawDue({ status: 'drawn', closesAt: NOW }, NOW), false);
});

test('days are read on the campsite\'s clock', () => {
  assert.equal(isoDay(Date.parse('2026-12-06T05:00:00Z')), '2026-12-05');
  assert.equal(hasNightsLeft({ stayUntil: '2026-12-06' }, NOW), true);
  assert.equal(hasNightsLeft({ stayUntil: '2026-12-05' }, NOW), false);
  assert.equal(hasNightsLeft({}, NOW), true);
});

test('only winners who had their hours and did not book are overdue', () => {
  const won = { id: 'late', status: 'won', wonAt: NOW - REPLY_HOURS * HOUR };
  const entries = [won, { ...won, id: 'in time', wonAt: won.wonAt + 1 }, { ...won, id: 'booked', checkIn: '2026-12-10', checkOut: '2026-12-12' },
    { ...won, id: 'declined', status: 'declined' }, { id: 'no time saved', status: 'won' }];
  assert.deepEqual(overdue(entries, NOW).map((e) => e.id), ['late']);
});

test('a free spot goes to someone not selected, never past the winner count or the last night', () => {
  const lottery = { winnerCount: 2, spotsFree: 1, stayUntil: '2026-12-20' };
  const entries = [{ id: 'a', status: 'won' }, { id: 'b', status: 'declined' }, { id: 'c', status: 'lost' }];
  assert.deepEqual(nextInLine(lottery, entries, NOW, 'seed'), ['c']);
  assert.deepEqual(nextInLine({ ...lottery, spotsFree: 0 }, entries, NOW, 'seed'), []);
  assert.deepEqual(nextInLine({ ...lottery, winnerCount: 1 }, entries, NOW, 'seed'), []);
  assert.deepEqual(nextInLine({ ...lottery, stayUntil: '2026-12-05' }, entries, NOW, 'seed'), []);
});
