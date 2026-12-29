import { idFor, type Point } from './ipo.ts'

/** What one website says about one IPO. Anything it does not show clearly is left out. */
export type Page = {
  url: string
  allotment?: string
  lists?: string
  /** First price after listing. */
  listed?: number
  size?: number
  lot?: number
  priceLow?: number
  priceHigh?: number
  opens?: string
  closes?: string
  gmp?: { rupees: number; time?: string }
  /** The website itself does not trust its number. */
  unverified?: number
  points: Point[]
}
export type SiteName = 'alphave' | 'ipomaster' | 'ipowiz' | 'ipomarket'

/** An IPO as NSE or BSE lists it. */
export type Official = {
  name: string
  board: 'Mainboard' | 'SME'
  priceLow: number
  priceHigh: number
  opens: string
  closes: string
  lotSize?: number
  lists?: string
  timesSubscribed?: number
  nse?: string
  bse?: string
}

const months = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec']
const two = (n: number | string) => String(n).padStart(2, '0')

/** "28 Dec 2026", "28-Dec-2026" and "28 December 2026" become 2026-12-28. */
export function day(text?: string | null) {
  const m = /(\d{1,2})[ -]([A-Za-z]{3})[a-z]*[ -](\d{4})/.exec(text ?? '')
  const month = m ? months.indexOf(m[2]!.toLowerCase()) + 1 : 0
  return month ? `${m![3]}-${two(month)}-${two(m![1]!)}` : undefined
}
const inIndia = (date: Date) => new Date(date.getTime() + 5.5 * 3_600_000).toISOString()
export const todayInIndia = (now: Date) => inIndia(now).slice(0, 10)
const number = (text?: string) => {
  if (text === undefined) return undefined
  const n = Number(text.replace(/[₹,+\s]|Rs/g, '').replace(/[−–]/g, '-'))
  return Number.isFinite(n) ? n : undefined
}
const amount = String.raw`[−-]?(?:₹|Rs ) ?[−-]?[\d,]*\.?\d+`

/** A website that gives only a day means the end of that day, or now if the day is not over. */
const endOf = (date: string, now: Date) => (date >= todayInIndia(now) ? now.toISOString() : new Date(`${date}T23:59:00+05:30`).toISOString())

/** AlphaVe writes "27 Dec, 8:30 pm" without a year. */
function moment(text: string, now: Date) {
  const m = /(\d{1,2}) ([A-Za-z]{3})[a-z]*,? (\d{1,2}):(\d{2}) ?([ap])m/i.exec(text)
  const month = m ? months.indexOf(m[2]!.toLowerCase()) + 1 : 0
  if (!m || !month) return undefined
  const hour = (Number(m[3]) % 12) + (m[5]!.toLowerCase() === 'p' ? 12 : 0)
  const at = (year: number) => new Date(`${year}-${two(month)}-${two(m[1]!)}T${two(hour)}:${m[4]}:00+05:30`)
  const year = Number(inIndia(now).slice(0, 4))
  const time = at(year).getTime() > now.getTime() + 86_400_000 ? at(year - 1) : at(year)
  return Number.isNaN(time.getTime()) ? undefined : time.toISOString()
}

export const plain = (html: string) =>
  html
    .replace(/<script[\s\S]*?<\/script>|<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/<!--[\s\S]*?-->/g, '')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&#8377;|&#x20b9;/gi, '₹')
    .replace(/&amp;/g, '&')
    .replace(/&nbsp;|&#x27;/g, ' ')
    .replace(/\s+/g, ' ')

const first = (text: string, pattern: RegExp) => pattern.exec(text)?.[1]
const band = (text: string, pattern: RegExp) => {
  const m = pattern.exec(text)
  return m ? { priceLow: number(m[1]), priceHigh: number(m[2]) } : {}
}
const rows = (text: string, pattern: RegExp, at: (m: RegExpExecArray) => string | undefined, value: number): Point[] =>
  [...text.matchAll(pattern)].flatMap(m => {
    const time = at(m)
    const rupees = number(m[value])
    return time && rupees !== undefined ? [{ at: time, rupees }] : []
  })
const part = (text: string, from: RegExp, to: string) => {
  const start = text.search(from)
  return start < 0 ? '' : text.slice(start).split(to)[0]!
}

/** One reader per website: page text in, facts out. A page that changed its words gives nothing, never a wrong fact. */
export const readers: Record<SiteName, (url: string, text: string, now: Date) => Page> = {
  alphave: (url, text, now) => {
    const said = new RegExp(`(?:GMP|IPO) is (${amount}),? as of (\\d{1,2} [A-Za-z]{3}, [\\d:]+ [ap]m)`, 'i').exec(text)
    const rupees = number(said?.[1])
    const time = said ? moment(said[2]!, now) : undefined
    const history = part(text, /GMP history · \d+ change/, 'A row appears')
    const points = rows(history, new RegExp(`(\\d{1,2} [A-Z][a-z]{2} \\d{1,2}:\\d{2} [AP]M) (${amount})`, 'g'), m => moment(m[1]!, now), 2)
    const doubted = /marks it unverified|unverified ·/.test(text)
    return {
      url,
      allotment: day(first(text, /Allotment finalised (?:Tentative )?[A-Za-z]{3}, (\d+ \w+ \d{4})/)),
      listed: number(first(text, /(?:\b[Ii]t|IPO listing price\? [^?₹]{2,90}?) listed at ₹([\d,.]*\d)/)),
      size: number(first(text, /issue size is ₹([\d,.]*\d) crore/)),
      ...(rupees === undefined || !time ? {} : doubted ? {} : { gmp: { rupees, time } }),
      unverified: doubted ? (rupees ?? number(first(text, new RegExp(`single-source (${amount})`)))) : undefined,
      points: doubted ? [] : points,
    }
  },
  ipomaster: (url, text, now) => {
    const rupees = number(first(text, new RegExp(`IPO GMP is (${amount})`)))
    const asOf = day(first(text, /as of (\d+ \w+ \d{4})/))
    return {
      url,
      gmp: rupees === undefined || !asOf ? undefined : { rupees, time: endOf(asOf, now) },
      points: rows(part(text, /Date GMP Change GMP %/, 'Est. listing = upper'), new RegExp(`(\\d{1,2} [A-Z][a-z]{2} \\d{4}) (?:\\(latest\\) )?(${amount})`, 'g'), m => endOf(day(m[1])!, now), 2),
    }
  },
  ipowiz: (url, text, now) => {
    const table = part(text, /Est\. Profit \d/, 'Based on today')
    const points = rows(table, new RegExp(`(\\d{1,2} [A-Z][a-z]{2} \\d{4}) (?:Today )?${amount} (${amount}) (?:Rs|₹)`, 'g'), m => endOf(day(m[1])!, now), 2)
    const rupees = number(first(text, new RegExp(`IPO GMP is (${amount}) today`)))
    const listed = /listed on (\d+ \w+ \d{4}) at ₹([\d,.]*\d)/.exec(text)
    return {
      url,
      lists: day(listed?.[1] ?? first(text, /Listing(?: Date)? (\d+ \w+ \d{4})/)),
      listed: number(listed?.[2]),
      size: number(first(text, /Issue Size ₹([\d,.]*\d) ?Cr/)),
      lot: number(first(text, /Lot Size ([\d,]+) shares/)),
      opens: day(first(text, /Open Date (\d+ \w+ \d{4})/)),
      closes: day(first(text, /Close Date (\d+ \w+ \d{4})/)),
      priceHigh: number(first(text, new RegExp(`Issue Price (${amount})`))),
      ...band(text, /Price Band ₹([\d.,]*\d) ?[-–] ?₹([\d.,]*\d)/),
      // Without a table the page only shows the time it was opened, so its number carries no time.
      gmp: rupees === undefined ? undefined : { rupees, ...(points[0] ? { time: points[0].at } : {}) },
      points,
    }
  },
  ipomarket: (url, text) => ({
    url,
    allotment: day(first(text, /Allotment (\d+ \w+ \d{4})/)),
    lists: day(first(text, /(?:Listing|Listed On) (\d+ \w+ \d{4})/)),
    listed: number(first(text, /Listing Price ₹([\d,.]*\d)/)),
    size: number(first(text, /Issue Size ₹([\d,.]*\d) Cr/)),
    lot: number(first(text, /Lot Size ([\d,]+)/)),
    opens: day(first(text, /Issue Opens (\d+ \w+ \d{4})/)),
    closes: day(first(text, /Issue Closes (\d+ \w+ \d{4})/)),
    ...band(text, /Price Band ₹([\d.,]*\d) ?[-–] ?₹([\d.,]*\d)/),
    // It stopped updating its GMP on 22 December 2026, so that number is never used.
    points: [],
  }),
}

/** A page counts only if it names this company and shows its price, so a wrong page is never used. */
export function isAbout(text: string, ipo: { name: string; priceHigh: number }) {
  const names = [idFor(ipo.name), ...(otherNames[idFor(ipo.name)] ?? [])].map(id => id.split('-')[0]!)
  const flat = text.replace(/,/g, '')
  return names.some(word => new RegExp(`\\b${word}`, 'i').test(flat)) && new RegExp(`(?:₹|Rs ) ?${ipo.priceHigh}(?:\\.0+)?(?![\\d.]*\\d)`).test(flat)
}

/** Names that websites use and that cannot be guessed from the company name. */
const otherNames: Record<string, string[]> = {
  'eco-fuel-systems-india': ['ecofuel-systems-india'],
  'oravel-stays': ['oyo'],
  'gujarat-victory-forgings': ['gujarat-victory-forging'],
  'sobo-films-holding': ['sobo-films-holdings'],
}

/** Every address a website might use for this company. */
export function addresses(site: SiteName, name: string, known: string[]) {
  const id = idFor(name)
  const names = [...new Set([id, id.replace(/-and-/g, '-'), id.replace(/-and-/g, ''), ...(otherNames[id] ?? [])])]
  const start = id.split('-').slice(0, 2).join('-')
  const listed = known.filter(slug => slug === start || slug.startsWith(start + '-') || names.some(n => slug === n || slug.startsWith(n + '-')))
  const all = [...new Set([...listed, ...names])]
  switch (site) {
    case 'alphave': return [...all.map(n => `https://www.alphave.in/ipo/${n}/gmp`), ...all.map(n => `https://www.alphave.in/ipo/${n}`)]
    case 'ipomaster': return names.map(n => `https://ipomaster.net/ipo/${n}-ipo/gmp`)
    case 'ipowiz': return [...new Set([...listed.map(n => `https://www.ipowiz.in/ipo/gmp/${n}`), ...names.flatMap(n => [`https://www.ipowiz.in/ipo/gmp/${n}-ipo`, `https://www.ipowiz.in/ipo/gmp/${n}-sme-ipo`])])]
    case 'ipomarket': return [...new Set([...listed.map(n => `https://www.ipomarket.in/ipo/${n}`), ...names.flatMap(n => [`https://www.ipomarket.in/ipo/${n}-ipo`, `https://www.ipomarket.in/ipo/${n}-sme-ipo`, `https://www.ipomarket.in/ipo/${n}`])])]
  }
}

const headers = {
  'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0 Safari/537.36',
  'Accept-Language': 'en-US,en;q=0.9',
}
/** Null means the website did not answer. An empty text means it has no such page. */
async function get(url: string, extra: Record<string, string> = {}): Promise<string | null> {
  for (let i = 0; i < 2; i++) {
    try {
      const answer = await fetch(url, { headers: { ...headers, ...extra }, signal: AbortSignal.timeout(15_000) })
      if (answer.ok) return await answer.text()
      if (answer.status === 404) return ''
    } catch { /* tried once more below */ }
    await new Promise(done => setTimeout(done, 700))
  }
  return null
}

/** The lists some websites have, to find a page whose address cannot be guessed. */
export async function readSlugs(): Promise<Partial<Record<SiteName, string[]>>> {
  const find = (texts: (string | null)[], pattern: RegExp) => [...new Set(texts.flatMap(t => [...(t ?? '').matchAll(pattern)].map(m => m[1]!)))]
  const [alphave, wiz, ...market] = await Promise.all([
    get('https://www.alphave.in/ipo'),
    get('https://www.ipowiz.in/sitemap.xml'),
    ...['gmp', 'ipo/upcoming', 'ipo/listed'].map(p => get(`https://www.ipomarket.in/${p}`)),
  ])
  return {
    alphave: find([alphave], /href="\/ipo\/([a-z0-9-]+)"/g),
    ipowiz: find([wiz], /\/ipo\/gmp\/([a-z0-9-]+)/g),
    ipomarket: find(market, /href="\/ipo\/([a-z0-9-]+)"/g).filter(s => !['open', 'upcoming', 'listed', 'closed'].includes(s)),
  }
}

/** The page of one website about one IPO. `down` means it did not answer. */
export async function readPage(site: SiteName, ipo: { name: string; priceHigh: number }, known: string[], now: Date): Promise<{ page?: Page; down?: boolean }> {
  let down = false
  for (const url of addresses(site, ipo.name, known)) {
    const html = await get(url)
    if (html === null) down = true
    if (!html) continue
    let text = plain(html)
    if (!isAbout(text, ipo)) continue
    // The issue size is only on AlphaVe's main page.
    if (site === 'alphave' && url.endsWith('/gmp')) text += ' ' + plain((await get(url.replace(/\/gmp$/, ''))) ?? '')
    return { page: readers[site](url, text, now) }
  }
  return down ? { down } : {}
}

type NseRow = Record<string, string | null | undefined>
/** NSE's own data: every IPO that closes later or closed after [since]. Null when NSE did not answer. */
export async function readNse(since: string): Promise<{ list: Official[]; detail: (ipo: Official) => Promise<Official> } | null> {
  const home = 'https://www.nseindia.in'
  const page = `${home}/market-data/all-upcoming-issues-ipo`
  let cookie = ''
  try {
    const answer = await fetch(page, { headers, signal: AbortSignal.timeout(15_000) })
    cookie = answer.headers.getSetCookie().map(c => c.split(';')[0]).join('; ')
    await answer.text()
  } catch { return null }
  const json = async (path: string) => {
    try { return JSON.parse((await get(home + path, { Cookie: cookie, Referer: page })) ?? '') as unknown } catch { return null }
  }
  const [past, upcoming, current] = (await Promise.all(['/api/public-past-issues', '/api/all-upcoming-issues?category=ipo', '/api/ipo-current-issue'].map(json))) as (NseRow[] | null)[]
  if (!Array.isArray(past) || !Array.isArray(upcoming)) return null

  const symbols = new Map<string, { symbol: string; series: string }>()
  const list = [
    ...past.filter(r => /^(Equity|SME)$/.test(r.securityType ?? '')).map(r => ({ name: r.company, symbol: r.symbol, sme: r.securityType === 'SME', price: r.priceRange, from: r.ipoStartDate, to: r.ipoEndDate, lists: day(r.listingDate) })),
    ...[...upcoming, ...(Array.isArray(current) ? current : [])].map(r => ({ name: r.companyName, symbol: r.symbol, sme: /SME/.test(r.series ?? ''), price: r.issuePrice, from: r.issueStartDate, to: r.issueEndDate, lists: undefined })),
  ].flatMap((r): Official[] => {
    const opens = day(r.from), closes = day(r.to), prices = readBand(r.price ?? '')
    if (!r.name || !r.symbol || !opens || !closes || closes < since || !prices) return []
    const series = r.sme ? 'SME' : 'EQ'
    symbols.set(idFor(r.name), { symbol: r.symbol, series })
    return [{
      name: r.name, board: r.sme ? 'SME' : 'Mainboard', ...prices, opens, closes, lists: r.lists,
      nse: `${home}/market-data/issue-information?symbol=${encodeURIComponent(r.symbol)}&series=${series}&type=Active`,
    }]
  })
  const unique = [...new Map(list.map(ipo => [idFor(ipo.name), ipo])).values()]

  return {
    list: unique,
    detail: async ipo => {
      const { symbol, series } = symbols.get(idFor(ipo.name))!
      const data = (await json(`/api/ipo-detail?symbol=${encodeURIComponent(symbol)}&series=${series}`)) as {
        issueInfo?: { dataList?: { title?: string; value?: string }[] }
        activeCat?: { dataList?: { category?: string; noOfTotalMeant?: string | number }[] }
      } | null
      const lot = data?.issueInfo?.dataList?.find(d => /^(bid lot|lot size|market lot|minimum order)/i.test(d.title ?? ''))?.value
      const total = Number(data?.activeCat?.dataList?.find(d => /^total$/i.test(d.category ?? ''))?.noOfTotalMeant)
      return {
        ...ipo,
        lotSize: number(first(lot ?? '', /([\d,]+)/)),
        // NSE shows 0 for every SME IPO.
        ...(ipo.board === 'Mainboard' && total > 0 ? { timesSubscribed: Math.round(total * 100) / 100 } : {}),
      }
    },
  }
}

/** "Rs.512 to Rs.539", "512.00 - 539.00" or "84.00". Only whole rupees, as the exchanges use. */
export function readBand(text: string) {
  const found = [...text.replace(/,/g, '').matchAll(/\d+(?:\.\d+)?/g)].map(m => Number(m[0])).filter(n => n > 0)
  const [priceLow, priceHigh = priceLow] = found
  if (!priceLow || !priceHigh || found.length > 2 || !Number.isInteger(priceLow) || !Number.isInteger(priceHigh) || priceLow > priceHigh) return undefined
  return { priceLow, priceHigh }
}

/** A line copied from BSE in a browser: id|number|IPO or FPO|status|board|price|opens|closes|lot|name */
export function readBseLine(line: string): Official | undefined {
  const [id, no, type, status, board, price, opens, closes, lot, ...name] = line.split('|').map(s => s.trim())
  const prices = readBand(price ?? '')
  const isDay = (d?: string) => /^\d{4}-\d{2}-\d{2}$/.test(d ?? '')
  if (!/^\d+$/.test(id ?? '') || !/^\d+$/.test(no ?? '') || !/^(IPO|FPO)$/.test(type ?? '') || !/^[FLH]$/.test(status ?? '') || !prices || !isDay(opens) || !isDay(closes) || !name[0]) return undefined
  const kind = status === 'H' ? 'idtype=2&status=H' : `idtype=1&status=${status}`
  return {
    name: name.join('|'), board: board === 'SME' ? 'SME' : 'Mainboard', ...prices, opens: opens!, closes: closes!,
    lotSize: /^\d+$/.test(lot ?? '') ? Number(lot) : undefined,
    bse: `https://www.bseindia.com/markets/publicIssues/DisplayIPO?id=${id}&type=${type}&${kind}&IPONo=${no}&startdt=${opens!.split('-').reverse().join('%2F')}`,
  }
}

/** The page scripts in websites.md end every line with this number, so a line that an AI changed, made up or kept from another day is noticed. */
export function lineCheck(line: string, now: Date) {
  let sum = 7
  for (const letter of now.toISOString().slice(0, 10) + line) sum = (sum * 31 + letter.codePointAt(0)!) % 1_000_003
  return String(sum)
}

/** The line without its check number, or nothing if they do not belong together. */
export function checkedLine(line: string, now: Date): string | undefined {
  const end = line.lastIndexOf('|')
  return end > 0 && lineCheck(line.slice(0, end), now) === line.slice(end + 1).trim() ? line.slice(0, end) : undefined
}

/** A line copied from greymarketpremium.com in a browser: name|issue price|GMP|estimated listing|page. The three numbers must add up. */
export function readGreyLine(line: string) {
  const [name, price, gmp, estimate, slug] = line.split('|').map(s => s.trim())
  const [p, g, e] = [number(price), number(gmp), number(estimate)]
  if (!name || p === undefined || g === undefined || e === undefined || Math.abs(p + g - e) > 0.011 || !/^[a-z0-9-]+-ipo$/.test(slug ?? '')) return undefined
  return { name, price: p, rupees: g, url: `https://greymarketpremium.com/ipo-detail.php?slug=${slug}` }
}
