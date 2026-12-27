import assert from 'node:assert/strict'
import { test } from 'node:test'
import { idFor, IpoInput, merge, middle, type Feed } from './ipo.ts'

const now = new Date('2026-12-28T06:30:00Z')
const empty: Feed = { updatedAt: '', ipos: [] }
const nse = 'https://www.nseindia.com/ipo'
const cable = {
  name: 'Oswal Cables', board: 'Mainboard', priceLow: 100, priceHigh: 106, lotSize: 141, minLots: 1,
  opens: '2026-12-28', closes: '2026-12-30', allotment: '2026-12-31', lists: '2027-01-04', source: nse,
} as const
const gmp = (...sources: [string, number, string?][]) => ({
  sources: sources.map(([host, rupees, websiteTime]) => ({ url: `https://${host}/gmp`, rupees, websiteTime })),
})
const run = (feed: Feed, ...inputs: object[]) => merge(feed, inputs.map(i => IpoInput.parse(i)), now)
const why = (feed: Feed, input: object) => run(feed, input).results[0]!.why ?? 'saved'

test('one company gets one id', () => {
  for (const name of ['Oswal Cables', 'Oswal Cables Ltd.', 'OSWAL CABLES LIMITED IPO']) assert.equal(idFor(name), 'oswal-cables')
  assert.equal(idFor('Eco Fuel Systems (India) Limited'), 'eco-fuel-systems-india')
})

test('the middle GMP is always a real one', () => {
  assert.equal(middle([18]), 18)
  assert.equal(middle([18, 14.25]), 14.25)
  assert.equal(middle([20, -5, 14]), 14)
})

test('adds, then updates only what was sent, and keeps the history', () => {
  const first = run(empty, { ...cable, gmp: gmp(['www.a.in', 10], ['b.in', 12]) })
  assert.equal(first.results[0]!.result, 'added')
  assert.equal(first.feed.ipos[0]!.gmp!.rupees, 10)

  const second = run(first.feed, { name: 'Oswal Cables Limited', gmp: gmp(['a.in', 15.5]) })
  assert.equal(second.feed.ipos.length, 1)
  const saved = second.feed.ipos[0]!
  assert.equal(saved.closes, '2026-12-30')
  assert.equal(saved.gmp!.rupees, 15.5)
  assert.deepEqual(second.history[0]!.changes.map(c => [c.what, c.from, c.to]), [['GMP on a.in', 10, 15.5], ['GMP on b.in', 12, null], ['GMP', 10, 15.5]])

  const listing = 'https://c.in/dates'
  const added = run(empty, { ...cable, listingSource: listing }).history[0]!.changes
  assert.deepEqual(added.filter(c => c.source === listing).map(c => c.what), ['allotment', 'lists'])

  const third = run(second.feed, { id: 'oswal-cables', name: 'Oswal Cables', closes: '2026-12-31', source: nse })
  assert.deepEqual(third.history[0]!.changes, [{ what: 'closes', from: '2026-12-30', to: '2026-12-31', source: nse }])
  assert.equal(third.feed.ipos[0]!.gmp!.rupees, 15.5)
  assert.equal(run(third.feed, { name: 'Oswal Cables', closes: '2026-12-31', source: nse }).results[0]!.result, 'no change')
})

test('an old number on a website stays old', () => {
  const saved = run(empty, { ...cable, gmp: gmp(['a.in', 18, '2026-12-22T19:32:00+05:30']) }).feed.ipos[0]!
  assert.equal(saved.gmp!.checkedAt, '2026-12-22T14:02:00.000Z')

  const both = run(empty, { ...cable, gmp: gmp(['a.in', 0, '2026-12-22T19:32:00+05:30'], ['b.in', 5.47]) }).feed.ipos[0]!
  assert.equal(both.gmp!.rupees, 5.47)
  assert.equal(both.gmp!.sources.length, 2)
})

test('keeps the listing price, issue size and official pages', () => {
  const listed = { ...cable, opens: '2026-12-18', closes: '2026-12-22', allotment: '2026-12-23', lists: '2026-12-28' }
  const pages = { nse: 'https://www.nseindia.in/market-data/issue-information?symbol=A', bse: 'https://www.bseindia.com/markets/publicIssues/DisplayIPO?id=1' }
  const first = run(empty, { ...listed, ...pages, issueSize: 435.5, listingPrice: 129.8 })
  const { nse: savedNse, bse, issueSize, listingPrice } = first.feed.ipos[0]!
  assert.deepEqual({ nse: savedNse, bse, issueSize, listingPrice }, { ...pages, issueSize: 435.5, listingPrice: 129.8 })
  // Links alone need no source, and sending the same ones again changes nothing.
  assert.equal(run(first.feed, { name: 'Oswal Cables', ...pages }).results[0]!.result, 'no change')
  assert.match(why(empty, { ...cable, listingPrice: 129.8 }), /it lists on 2027-01-04/)
  for (const nse of ['https://nseindia.in.example.com/x', 'https://example.com/nseindia.in', 'http://www.nseindia.in/x']) {
    assert.equal(IpoInput.safeParse({ ...cable, nse }).success, false, nse)
  }
})

test('refuses broken data without losing the rest', () => {
  const mixed = run(empty, { ...cable, closes: '2026-12-01' }, { ...cable, name: 'Good Company' })
  assert.deepEqual(mixed.results.map(r => r.result), ['refused', 'added'])
  assert.deepEqual(mixed.feed.ipos.map(i => i.name), ['Good Company'])

  assert.match(why(empty, { ...cable, closes: '2026-12-01' }), /closes .* before opens/)
  assert.match(why(empty, { ...cable, priceLow: 200 }), /priceLow is above/)
  assert.match(why(empty, { ...cable, source: undefined }), /source is missing/)
  assert.match(why(empty, { name: 'Oswal Cables', gmp: gmp(['a.in', 5]) }), /also needs: board/)
  assert.match(why(empty, { ...cable, id: 'typo' }), /no saved IPO/)
  assert.match(why(empty, { ...cable, gmp: gmp(['a.in', 5], ['www.a.in', 6]) }), /listed twice/)
  assert.match(why(empty, { ...cable, gmp: gmp(['a.in', 5, '2027-01-01T00:00:00Z']) }), /future/)
  assert.match(why(empty, { ...cable, gmp: gmp(['a.in', -106]) }), /worth nothing/)
  for (const bad of [{ opens: '28 Dec' }, { opens: '2026-02-30' }, { gmp: { sources: [] } }, { gmp: { sources: [{ rupees: 5 }] } }, { gmp: { sources: [{ url: 'alphave', rupees: 5 }] } }, { price: 5 }]) {
    assert.equal(IpoInput.safeParse({ ...cable, ...bad }).success, false, JSON.stringify(bad))
  }
})
