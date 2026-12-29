import assert from 'node:assert/strict'
import { test } from 'node:test'
import { decide, sameCompany } from './check.ts'
import { IpoInput, merge, type Ipo } from './ipo.ts'
import { checkedLine, day, isAbout, lineCheck, readBand, readBseLine, readers, readGreyLine, type Official } from './websites.ts'

const now = new Date('2026-12-27T16:30:00Z') // 10 pm in India
const read = (site: keyof typeof readers, text: string) => readers[site](`https://${site}.example/x`, text, now)

test('reads each website, and nothing when its words change', () => {
  const alphave = read('alphave', 'Oswal Cables IPO GMP is ₹5.47 as of 27 Dec, 8:30 pm — +5.2% Allotment finalised Tentative Thu, 31 Dec 2026 By MUFG. The issue size is ₹435 crore. GMP history · 2 changes since 21 Dec Date GMP Change Est. listing 26 Dec 4:45 PM ₹ 5.47 +5.47 ₹ 111.47 + 5.2 % 21 Dec 7:06 PM ₹ 0 — ₹ 106 A row appears only 1 Dec 1:00 PM ₹ 99')
  assert.deepEqual(alphave.gmp, { rupees: 5.47, time: '2026-12-27T15:00:00.000Z' })
  assert.deepEqual(alphave.points, [{ at: '2026-12-26T11:15:00.000Z', rupees: 5.47 }, { at: '2026-12-21T13:36:00.000Z', rupees: 0 }])
  assert.deepEqual([alphave.allotment, alphave.size], ['2026-12-31', 435])
  assert.equal(read('alphave', 'The grey market premium reported for the Sagar Limited IPO is ₹0 as of 27 Dec, 8:30 pm — no premium').gmp!.rupees, 0)
  assert.equal(read('alphave', 'X IPO GMP is ₹-4 as of 27 Dec, 8:30 pm').gmp!.rupees, -4)
  assert.equal(read('alphave', 'What was the Eco Fuel Systems (India) IPO listing price? Eco Fuel Systems (India) Limited listed at ₹90, a discount of 16.7% on the ₹108 issue price.').listed, 90)
  assert.equal(read('alphave', 'It listed at ₹807.4, a premium.').listed, 807.4)
  assert.equal(read('alphave', 'What was the X IPO listing price? X has not listed yet. When did Y list? Y listed at ₹50.').listed, undefined)

  const doubted = read('alphave', 'X IPO is ₹50 as of 27 Dec, 8:30 pm. so this page marks it unverified. GMP history · 1 change since 26 Dec 26 Dec 4:45 PM ₹ 50 +30')
  assert.deepEqual([doubted.gmp, doubted.unverified, doubted.points], [undefined, 50, []])

  const master = read('ipomaster', 'X IPO GMP is ₹264.50 (49%) as of 26 Dec 2026, giving Date GMP Change GMP % 26 Dec 2026 (latest) ₹264.50 0 49.07% ₹803.50 +₹7,141.50 25 Dec 2026 ₹266 -₹1.50 Est. listing = upper price band 24 Dec 2026 ₹1')
  assert.deepEqual(master.gmp, { rupees: 264.5, time: '2026-12-26T18:29:00.000Z' })
  assert.deepEqual(master.points.map(p => p.rupees), [264.5, 266])

  const wiz = read('ipowiz', 'IPO GMP is Rs 271.00 today. Issue Price Rs 539.00 Lot Size 27 shares Listing 28 Dec 2026 Est. Profit 23 Dec 2026 Today Rs 539.00 Rs 271.00 Rs 810.00 ( + 50.28 %) Rs 7,317.00 22 Dec 2026 Rs 539.00 Rs 270.00 Rs 809.00')
  assert.deepEqual(wiz.gmp, { rupees: 271, time: '2026-12-23T18:29:00.000Z' })
  assert.deepEqual([wiz.points.map(p => p.rupees), wiz.priceHigh, wiz.lists, wiz.listed], [[271, 270], 539, '2026-12-28', undefined])
  // Without a table there is no honest time.
  assert.deepEqual(read('ipowiz', 'IPO GMP is Rs 6.00 today.').gmp, { rupees: 6 })

  for (const site of Object.keys(readers) as (keyof typeof readers)[]) {
    const { url, points, ...facts } = read(site, 'We have a new design! Premium: 45 rupees, listing soon, price 100 to 106.')
    assert.deepEqual([points, Object.values(facts).filter(v => v !== undefined)], [[], []], site)
  }
})

test('a page about another company or price is never used', () => {
  const ipo = { name: 'Oswal Cables Limited', priceHigh: 106 }
  assert.equal(isAbout('Oswal Cables IPO, upper band ₹106', ipo), true)
  assert.equal(isAbout('Oswal Cables IPO Issue Price Rs 106.00', ipo), true)
  assert.equal(isAbout('Oswal Cables IPO, upper band ₹1,060 or ₹106.5', ipo), false)
  assert.equal(isAbout('Other Cables IPO, upper band ₹106', ipo), false)
  assert.equal(sameCompany('Ecofuel Systems India', 'Eco Fuel Systems (India) Limited'), true)
  assert.equal(sameCompany('SF Sobo Films Holdings', 'Sobo Films Holding Limited'), true)
  assert.equal(sameCompany('Shree Balajee Tapes', 'Shree Siddhivinayak Greentech'), false)
})

test('a wrongly copied line is thrown away', () => {
  const real = 'Anjali Labtech|539.00|+270|809.00|anjali-labtech-ipo'
  // The same number the script in websites.md gives in a browser.
  const signed = `${real}|${lineCheck(real, now)}`
  assert.equal(checkedLine(signed, now), real)
  assert.equal(checkedLine(signed.replace('+270|809', '+271|810'), now), undefined)
  assert.equal(checkedLine(signed, new Date('2026-12-28T10:00:00Z')), undefined)
  assert.equal(checkedLine(real, now), undefined)
  assert.deepEqual(readGreyLine('Anjali Labtech|539.00|+270|809.00|anjali-labtech-ipo'), { name: 'Anjali Labtech', price: 539, rupees: 270, url: 'https://greymarketpremium.com/ipo-detail.php?slug=anjali-labtech-ipo' })
  for (const wrong of ['Anjali Labtech|539.00|+207|809.00|anjali-labtech-ipo', 'Anjali Labtech|539.00|+270', 'A|-|-|-|a-ipo']) assert.equal(readGreyLine(wrong), undefined, wrong)
  const line = '5011|8167|FPO|H|SME|84.00|2026-12-22|2026-12-24|1600|MAHARAJA POLYFAB LIMITED'
  assert.deepEqual([readBseLine(line)!.priceHigh, readBseLine(line)!.lotSize], [84, 1600])
  assert.match(readBseLine(line)!.bse!, /id=5011&type=FPO&idtype=2&status=H&IPONo=8167&startdt=22%2F12%2F2026$/)
  for (const wrong of [line.replace('5011', 'x'), line.replace('84.00', ''), line.replace('2026-12-22', '22 Dec'), line.replace('FPO', 'RI')]) assert.equal(readBseLine(wrong), undefined, wrong)
  assert.deepEqual(readBand('Rs.512 to Rs.539'), { priceLow: 512, priceHigh: 539 })
  assert.equal(readBand('[.]'), undefined)
  assert.equal(day('28-Dec-2026'), '2026-12-28')
})

const url = (site: string) => `https://${site}.example/x`
const base: Official = { name: 'OSWAL CABLES LIMITED', board: 'Mainboard', priceLow: 100, priceHigh: 106, opens: '2026-12-28', closes: '2026-12-30', lotSize: 141, nse: 'https://www.nseindia.in/x' }
const time = '2026-12-27T15:00:00.000Z'
const a = { url: url('alphave'), points: [], allotment: '2026-12-31', gmp: { rupees: 5, time } }
const m = { url: url('ipomarket'), points: [], allotment: '2026-12-31', lists: '2027-01-04' }
const w = { url: url('ipowiz'), points: [], lists: '2027-01-04', gmp: { rupees: 6, time } }
const save = (d: ReturnType<typeof decide>) => merge({ updatedAt: '', ipos: [] }, [IpoInput.parse(d.input)], now).feed.ipos[0] as Ipo

test('a new IPO is added only when two websites agree', () => {
  const ipo = save(decide(base, undefined, { alphave: a, ipomarket: m, ipowiz: w }, undefined, now))
  assert.deepEqual([ipo.name, ipo.allotment, ipo.lists, ipo.minLots, ipo.gmp!.rupees], ['Oswal Cables', '2026-12-31', '2027-01-04', 1, 5])
  const none = (official: Official, pages: Parameters<typeof decide>[2]) => assert.equal(decide(official, undefined, pages, undefined, now).input, undefined)
  none(base, { alphave: a, ipowiz: w })
  none(base, { alphave: { ...a, allotment: '2027-01-01' }, ipomarket: m, ipowiz: w })
  none(base, { alphave: a, ipomarket: m, ipowiz: { ...w, lists: '2027-01-05' } })
  none({ ...base, lotSize: undefined }, { alphave: a, ipomarket: m, ipowiz: w })
  // Copied from BSE by hand: two websites must show the same price, dates and lot.
  const { nse, ...bse } = { ...base, bse: 'https://www.bseindia.com/x' }
  const same = { priceHigh: 106, opens: base.opens, closes: base.closes, lot: 141 }
  none(bse, { alphave: a, ipomarket: { ...m, ...same }, ipowiz: { ...w, ...same, lot: 140 } })
  assert.ok(decide(bse, undefined, { alphave: a, ipomarket: { ...m, ...same }, ipowiz: { ...w, ...same } }, undefined, now).input)
})

test('a GMP nobody else supports is left out', () => {
  const saved = save(decide(base, undefined, { alphave: a, ipomarket: m, ipowiz: w }, undefined, now))
  const sources = (pages: Parameters<typeof decide>[2], grey?: Parameters<typeof decide>[3]) =>
    decide(base, saved, { ipomarket: m, ...pages }, grey, now).input!.gmp?.sources.map(s => s.rupees)
  const grey = (rupees: number) => ({ name: 'Oswal Cables', price: 106, rupees, url: 'https://greymarketpremium.com/x' })
  assert.deepEqual(sources({ alphave: { ...a, gmp: { rupees: 60, time } }, ipowiz: w }), [6])
  assert.deepEqual(sources({ alphave: { ...a, gmp: { rupees: 60, time } }, ipowiz: { ...w, gmp: { rupees: 58, time } } }), [60, 58])
  assert.deepEqual(sources({ alphave: a, ipowiz: w }, grey(90)), [5, 6])
  // AlphaVe doubts 50, so the same 50 elsewhere is not trusted either.
  assert.deepEqual(sources({ alphave: { ...a, gmp: undefined, unverified: 50 }, ipowiz: { ...w, gmp: { rupees: 50, time } } }, grey(0)), [0])
  // A website that is down keeps its last number with its old time, but not for more than two days.
  const later = decide(base, saved, { ipomarket: m, ipowiz: w }, undefined, now).input!.gmp!.sources
  assert.deepEqual(later.map(s => [s.rupees, s.websiteTime]), [[6, time], [5, time]])
  assert.equal(decide(base, saved, { ipomarket: m }, undefined, new Date(now.getTime() + 3 * 86_400_000)).input!.gmp, undefined)
  const past = { ...a, points: [{ at: time, rupees: 5 }, { at: '2026-12-26T15:00:00.000Z', rupees: 120 }] }
  assert.deepEqual(decide(base, saved, { alphave: past, ipomarket: m }, undefined, now).input!.gmpHistory![0]!.points.map(p => p.rupees), [5])
})

test('a listing price needs its day and two websites', () => {
  const saved = save(decide(base, undefined, { alphave: a, ipomarket: m, ipowiz: w }, undefined, now))
  const price = (day: string, x?: number, y?: number, z?: number) =>
    decide(base, saved, { alphave: { ...a, listed: x }, ipowiz: { ...w, listed: y }, ipomarket: { ...m, listed: z } }, undefined, new Date(`${day}T06:00:00Z`)).input!.listingPrice
  assert.equal(price('2027-01-04', 129.8, 129.8), 129.8)
  assert.equal(price('2027-01-04', 129.8, undefined, 130), 129.8)
  assert.equal(price('2027-01-03', 129.8, 129.8), undefined)
  assert.equal(price('2027-01-04', 129.8), undefined)
  assert.equal(price('2027-01-04', 129.8, 140, 120), undefined)
  assert.equal(price('2027-01-04', 1298, 1298), undefined)
})
