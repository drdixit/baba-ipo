import { idFor, site, type Feed, type Ipo, type IpoInput, type Point, type Source } from './ipo.ts'
import { checkedLine, readBseLine, readGreyLine, readNse, readPage, readSlugs, todayInIndia, type Official, type Page, type SiteName } from './websites.ts'

const hour = 3_600_000
const sites: SiteName[] = ['alphave', 'ipomaster', 'ipowiz', 'ipomarket']
export type Pages = Partial<Record<SiteName, Page>>
export type Grey = NonNullable<ReturnType<typeof readGreyLine>>

/** A value that at least two websites give. */
const agreed = <T>(values: (T | undefined)[], same: (a: T, b: T) => boolean = (a, b) => a === b) => {
  const known = values.filter(v => v !== undefined) as T[]
  return known.find((a, i) => known.some((b, j) => j !== i && same(a, b)))
}

/** The same company, also when a website leaves out a word: "Eco Fuel" and "Ecofuel", "Holding" and "Holdings". */
export const sameCompany = (a: string, b: string) => {
  const [x, y] = [a, b].map(n => idFor(n).replace(/-and-|-/g, '').replace(/s$/, '')) as [string, string]
  return x === y || (Math.min(x.length, y.length) >= 10 && (x.endsWith(y) || y.endsWith(x) || x.startsWith(y) || y.startsWith(x)))
}

/** Turns what the websites say about one IPO into what may be saved. Whatever is not certain becomes a note instead. */
export function decide(official: Official | undefined, saved: Ipo | undefined, pages: Pages, grey: Grey | undefined, now: Date): { input?: IpoInput; notes: string[] } {
  const base = official ?? saved!
  const name = saved?.name ?? tidyName(base.name)
  const notes: string[] = []
  const note = (text: string) => { notes.push(`${name}: ${text}`) }
  const today = todayInIndia(now)
  const { alphave, ipomaster, ipowiz, ipomarket } = pages

  // Price, dates and lot come from the exchange. For an IPO that is only on BSE they were copied by hand, so two websites must confirm them.
  let facts: Partial<Official> | undefined = official
  if (official && !official.nse) {
    const confirms = [ipomarket, ipowiz].filter(p => p && p.priceHigh === official.priceHigh && p.opens === official.opens && p.closes === official.closes && (!official.lotSize || p.lot === official.lotSize))
    if (confirms.length < 2) {
      if (!saved) return { notes: [`${name}: not added, because two websites do not confirm what BSE shows`] }
      facts = undefined
    }
  }
  if (facts && !facts.lotSize && !saved) return { notes: [`${name}: not added, because the exchange shows no lot size yet`] }

  const allotment = agreed([alphave?.allotment, ipomarket?.allotment])
  const lists = agreed([official?.lists, ipomarket?.lists, ipowiz?.lists])
  if (!saved && (!allotment || !lists)) return { notes: [`${name}: not added yet, because two websites do not give the same allotment and listing dates`] }
  if (saved && alphave?.allotment && ipomarket?.allotment && !allotment) note(`allotment date differs (${alphave.allotment} and ${ipomarket.allotment}), kept ${saved.allotment}`)

  const listsOn = lists ?? saved!.lists
  let listingPrice: number | undefined
  if (listsOn <= today && !saved?.listingPrice) {
    // IPO Market rounds to whole rupees, so the exact number comes from one of the others.
    const exact = [alphave?.listed, ipowiz?.listed].filter(p => p !== undefined)
    listingPrice = agreed(exact) ?? exact.find(p => ipomarket?.listed !== undefined && Math.abs(p - ipomarket.listed) <= 0.5)
    const factor = (listingPrice ?? base.priceHigh) / base.priceHigh
    if (factor < 0.3 || factor > 4) { note(`listing price ${listingPrice} looks wrong, not saved`); listingPrice = undefined }
    if (listingPrice === undefined && exact.length) note(`listing price waits for a second website (${exact.join(' and ')})`)
    if (listingPrice === undefined && !exact.length && listsOn < today) note(`should have listed on ${listsOn}, but no website shows a listing price`)
  }
  const issueSize = saved?.issueSize ?? agreed([ipomarket?.size, ipowiz?.size, alphave?.size], (a, b) => Math.abs(a - b) <= 0.1)

  const exchange = facts?.nse ?? facts?.bse
  const listing = (listingPrice !== undefined ? alphave ?? ipowiz : undefined) ?? ipomarket ?? alphave
  const wanted: Partial<IpoInput> = {
    ...(facts ? { priceLow: facts.priceLow, priceHigh: facts.priceHigh, opens: facts.opens, closes: facts.closes } : {}),
    ...(facts && !saved ? { board: facts.board, minLots: facts.board === 'SME' ? 2 : 1 } : {}),
    ...(facts?.lotSize ? { lotSize: facts.lotSize } : {}),
    ...(facts?.timesSubscribed ? { timesSubscribed: facts.timesSubscribed } : {}),
    allotment, lists, issueSize, listingPrice,
  }
  const changed = Object.entries(wanted).filter(([key, value]) => value !== undefined && saved?.[key as keyof Ipo] !== value)
  const input = { name, ...(saved ? { id: saved.id } : {}), ...Object.fromEntries(changed) } as IpoInput
  if (changed.length) {
    const source = exchange ?? listing?.url
    if (!source) return { notes: [...notes, `${name}: no page to name as the source`] }
    input.source = source
    if (listing) input.listingSource = listing.url
  }
  if (facts?.nse) input.nse = facts.nse
  if (facts?.bse) input.bse = facts.bse

  // When even AlphaVe doubts the number, half a history would mislead more than none.
  const history = alphave?.unverified !== undefined ? [] : oldNumbers(pages, base.priceHigh, note)
  if (history.length) input.gmpHistory = history
  if (listsOn > today || (listsOn === today && !listingPrice && !saved?.listingPrice)) {
    const sources = currentNumbers(pages, grey, saved, base.priceHigh, now, note)
    if (sources.length) input.gmp = { sources }
  }
  return { input, notes }
}

type Current = NonNullable<IpoInput['gmp']>['sources'][number]

function currentNumbers(pages: Pages, grey: Grey | undefined, saved: Ipo | undefined, price: number, now: Date, note: (text: string) => void): Current[] {
  const found: Current[] = []
  for (const name of ['alphave', 'ipomaster', 'ipowiz'] as const) {
    const page = pages[name]
    if (page?.gmp) found.push({ url: page.url, rupees: page.gmp.rupees, ...(page.gmp.time ? { websiteTime: page.gmp.time } : {}) })
  }
  if (grey) found.push({ url: grey.url, rupees: grey.rupees })
  // A website that did not answer keeps its last number and that number's own time.
  const read = new Set([...found.map(s => site(s.url)), ...Object.values(pages).map(p => site(p.url))])
  for (const s of saved?.gmp?.sources ?? []) if (!read.has(site(s.url))) found.push({ url: s.url, rupees: s.rupees, websiteTime: s.seenAt })

  const recent = found.filter(s => !s.websiteTime || now.getTime() - Date.parse(s.websiteTime) <= 48 * hour)
  const doubted = pages.alphave?.unverified
  if (doubted !== undefined) note(`AlphaVe marks its GMP of ₹${doubted} as unverified, so that number was left out everywhere`)
  const trusted = recent.filter(s => doubted === undefined || Math.abs(s.rupees - doubted) > price * 0.05)
  const last = new Map<string, Source>(saved?.gmp?.sources.map(s => [site(s.url), s]))
  return trusted.filter(s => {
    const before = last.get(site(s.url))?.rupees
    const odd = Math.abs(s.rupees) > price * 0.6 || (before !== undefined && Math.abs(s.rupees - before) > price * 0.25)
    const backed = trusted.some(o => o !== s && Math.abs(o.rupees - s.rupees) <= price * 0.1)
    if (odd && !backed) note(`₹${s.rupees} on ${site(s.url)} is far from the others or from last time, left out`)
    return !odd || backed
  })
}

function oldNumbers(pages: Pages, price: number, note: (text: string) => void) {
  const all = sites.flatMap(name => (pages[name]?.points.length ? [pages[name]!] : []))
  const highest = (page: Page) => Math.max(...page.points.map(p => p.rupees))
  return all.map(page => ({
    url: page.url,
    points: page.points.filter((p: Point) => {
      const fine = Math.abs(p.rupees) <= price * 0.6 || all.some(other => other !== page && highest(other) >= p.rupees * 0.8)
      if (!fine) note(`past number ₹${p.rupees} on ${site(page.url)} is not backed by another website, left out`)
      return fine
    }),
  })).filter(h => h.points.length)
}

/** "APAR ADVERTISERS LIMITED" becomes "Apar Advertisers". */
export const tidyName = (name: string) => {
  const short = name.replace(/\s*\b(limited|ltd)\b\.?/gi, '').trim()
  return short === short.toUpperCase() ? short.toLowerCase().replace(/\b\w/g, c => c.toUpperCase()) : short
}

const daysFrom = (date: string, days: number) => new Date(Date.parse(date) + days * 24 * hour).toISOString().slice(0, 10)

/** Reads every website and returns what may be saved. The numbers go straight from the pages to the app: no AI types them. */
export async function check(feed: Feed, bseLines: string[], greyLines: string[], now: Date) {
  const today = todayInIndia(now)
  const notes: string[] = []
  const [nse, slugs] = await Promise.all([readNse(daysFrom(today, -30)), readSlugs()])
  if (!nse) notes.push('NSE did not answer. Prices and dates were not checked this time, and new IPOs were not added.')

  const copied = <T>(lines: string[], read: (line: string) => T | undefined, from: string): T[] => {
    if (!lines.length) notes.push(`${from}: no lines were passed`)
    const good = lines.flatMap(line => checkedLine(line, now) ?? [])
    if (good.length < lines.length) notes.push(`${from}: ${lines.length - good.length} of ${lines.length} lines were not copied exactly and were left out`)
    const unread = good.filter(line => !read(line))
    if (unread.length) notes.push(`${from}: these lines have no usable price or date yet: ${unread.slice(0, 3).join(' ; ')}`)
    return good.flatMap(line => read(line) ?? [])
  }
  const bse = copied(bseLines, readBseLine, 'BSE')
  const grey = copied(greyLines, readGreyLine, 'greymarketpremium.com')

  // NSE first, then its BSE page, then those that are only on BSE.
  const official: Official[] = (nse?.list ?? []).map(ipo => {
    const twin = bse.find(b => sameCompany(b.name, ipo.name))
    if (!twin) return ipo
    const same = twin.priceHigh === ipo.priceHigh && twin.opens === ipo.opens && twin.closes === ipo.closes
    if (!same) notes.push(`${tidyName(ipo.name)}: BSE and NSE show different prices or dates, NSE was used`)
    return same ? { ...ipo, bse: twin.bse } : ipo
  })
  if (nse) official.push(...bse.filter(b => b.closes >= daysFrom(today, -30) && !nse.list.some(n => sameCompany(n.name, b.name))))

  const pairs: { official?: Official; saved?: Ipo }[] = official.map(o => ({
    official: o,
    // A similar name is not enough to change a saved IPO: its price or opening day must match too.
    saved: feed.ipos.find(i => i.id === idFor(o.name)) ?? feed.ipos.find(i => sameCompany(i.name, o.name) && (i.priceHigh === o.priceHigh || i.opens === o.opens)),
  }))
  for (const saved of feed.ipos) if (!pairs.some(p => p.saved?.id === saved.id)) pairs.push({ saved })
  // A listed IPO is finished once it has its price and its last GMP numbers.
  const open = pairs.filter(({ saved }) => !saved || !saved.listingPrice || saved.lists >= daysFrom(today, -2))

  const down = new Map<SiteName, number>()
  const found = new Map<SiteName, number>()
  const numbers = new Map<SiteName, number>()
  const inputs: IpoInput[] = []
  const queue = [...open]
  await Promise.all(Array.from({ length: 5 }, async () => {
    for (let pair = queue.shift(); pair; pair = queue.shift()) {
      const detailed = pair.official?.nse && nse ? await nse.detail(pair.official) : pair.official
      const target = detailed ?? pair.saved!
      const pages: Pages = {}
      await Promise.all(sites.map(async name => {
        const { page, down: failed } = await readPage(name, target, slugs[name] ?? [], now)
        if (failed) down.set(name, (down.get(name) ?? 0) + 1)
        if (!page) return
        pages[name] = page
        found.set(name, (found.get(name) ?? 0) + 1)
        if (page.gmp || page.points.length || page.unverified !== undefined || page.lists) numbers.set(name, (numbers.get(name) ?? 0) + 1)
      }))
      const row = grey.find(g => sameCompany(g.name, target.name))
      if (row && row.price !== target.priceHigh) notes.push(`${tidyName(target.name)}: greymarketpremium.com shows another issue price (${row.price}), its GMP was left out`)
      const decision = decide(detailed, pair.saved, pages, row?.price === target.priceHigh ? row : undefined, now)
      notes.push(...decision.notes)
      if (decision.input) inputs.push(decision.input)
    }
  }))

  for (const [name, count] of down) notes.push(`${name}: did not answer for ${count} IPOs, their last numbers were kept`)
  for (const name of sites) {
    const right = found.get(name) ?? 0
    if (open.length > 2 && !right && !down.get(name)) notes.push(`${name}: no page found for any IPO. The website may have changed.`)
    if (right > 2 && !numbers.get(name)) notes.push(`${name}: its pages open but nothing could be read. The website changed its words.`)
  }
  const gmpSites = (['alphave', 'ipomaster', 'ipowiz'] as const).filter(name => numbers.get(name)).length
  return { inputs, notes: [...new Set(notes)].sort(), checked: open.length, enough: open.length === 0 || gmpSites > 0 }
}
