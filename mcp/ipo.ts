import * as z from 'zod'

const day = z.iso.date()
const url = z.url({ protocol: /^https?$/ })
/** Only the exchange's own website, so a wrong link can never be shown as official. */
const officialPage = (hostname: RegExp) => z.url({ protocol: /^https$/, hostname })
const time = z.iso.datetime({ offset: true })

/** What the AI sends. Only `name` is always needed: for a saved IPO, anything left out keeps its old value. */
export const IpoInput = z.strictObject({
  id: z.string().regex(/^[a-z0-9-]+$/).optional().describe('From get_ipos. Send it when updating a saved IPO. Leave out for a new one.'),
  name: z.string().trim().min(2).max(80).describe('Company name without "Limited" or "IPO", such as "Oswal Cables"'),
  board: z.enum(['Mainboard', 'SME']).optional(),
  priceLow: z.number().int().positive().optional().describe('Lower end of the price band, in rupees'),
  priceHigh: z.number().int().positive().optional().describe('Upper end. The same as priceLow for a fixed price'),
  lotSize: z.number().int().positive().optional().describe('Shares in ONE lot'),
  minLots: z.number().int().positive().optional().describe('Fewest lots a retail investor can apply for: usually 1 for Mainboard, 2 for SME'),
  opens: day.optional().describe('YYYY-MM-DD'),
  closes: day.optional(),
  allotment: day.optional(),
  lists: day.optional(),
  timesSubscribed: z.number().nonnegative().optional().describe('Total subscription, such as 42.69'),
  issueSize: z.number().positive().optional().describe('Total issue size in crore rupees, such as 435.5'),
  listingPrice: z.number().positive().optional().describe('Price of the first trade on the listing day, in rupees. Only after it has listed. Never an estimate.'),
  source: url.optional().describe('Exact page the facts above were read from. Needed whenever any of them is sent. Prefer NSE or BSE.'),
  listingSource: url.optional().describe('Page for allotment, lists and listingPrice, when it is a different one.'),
  nse: officialPage(/(^|\.)nseindia\.(in|com)$/).optional().describe('NSE page of this IPO, not a list of IPOs'),
  bse: officialPage(/(^|\.)bseindia\.com$/).optional().describe('BSE page of this IPO, not a list of IPOs'),
  gmp: z
    .strictObject({
      sources: z
        .array(
          z.strictObject({
            url: url.describe('The page about this IPO on that website, because people open it from the app. Not a list of many IPOs.'),
            rupees: z.number().describe('GMP in rupees exactly as the page shows it. Can be 0 or negative. Never a percentage.'),
            websiteTime: time.optional().describe('When the website says it last updated this number, such as 2026-12-27T11:45:00+05:30. Leave out if it does not say.'),
          }),
        )
        .min(1)
        .max(10),
    })
    .optional()
    .describe('Every website that shows a GMP for this IPO now. Replaces the saved list. Leave out if no website shows one.'),
  gmpHistory: z
    .array(
      z.strictObject({
        url: url.describe('The page about this IPO on that website'),
        points: z.array(z.strictObject({ at: time, rupees: z.number() })).min(1).max(200),
      }),
    )
    .max(10)
    .optional()
    .describe('Older GMP numbers a website itself lists for this IPO, such as a day-wise table. For a row with only a day, use 23:59 of that day, or the time now if it is today. Works for listed IPOs too.'),
})
export type IpoInput = z.infer<typeof IpoInput>

/** `was` is the number this website showed before the current one. */
export type Source = { url: string; rupees: number; seenAt: string; was?: number }
export type Point = { at: string; rupees: number }
/** Every number one website showed for one IPO, oldest first. Only changes are kept. */
export type SiteHistory = { url: string; points: Point[] }
export type Gmp = { rupees: number; checkedAt: string; sources: Source[] }
export type Ipo = {
  id: string
  name: string
  board: string
  priceLow: number
  priceHigh: number
  lotSize: number
  minLots: number
  opens: string
  closes: string
  allotment: string
  lists: string
  timesSubscribed?: number
  issueSize?: number
  listingPrice?: number
  nse?: string
  bse?: string
  gmp?: Gmp
}
/** The one document the app reads. `parseFeed` in the app must understand it. */
export type Feed = { updatedAt: string; ipos: Ipo[] }

export type Change = { what: string; from: string | number | null; to: string | number | null; source: string }
export type History = { at: string; ipo: string; name: string; changes: Change[] }
export type Result = { name: string; id?: string; result: 'added' | 'updated' | 'no change' | 'refused'; why?: string }

const required = ['board', 'priceLow', 'priceHigh', 'lotSize', 'minLots', 'opens', 'closes', 'allotment', 'lists'] as const
const facts = [...required, 'timesSubscribed', 'issueSize', 'listingPrice'] as const
const links = ['nse', 'bse'] as const

/** "Oswal Cables Ltd." and "Oswal Cables Limited IPO" are the same company. */
export const idFor = (name: string) =>
  name
    .toLowerCase()
    .replace(/&/g, ' and ')
    .replace(/\((india)\)/g, ' $1 ')
    .replace(/[^a-z0-9]+/g, ' ')
    .replace(/\b(limited|ltd|private|pvt|ipo)\b/g, ' ')
    .trim()
    .replace(/\s+/g, '-')

export const site = (link: string) => new URL(link).hostname.replace(/^www\./, '')

/** With an even count, the lower of the two middle numbers: always a number a website really shows, never the hopeful one. */
export const middle = (numbers: number[]) => numbers.toSorted((a, b) => a - b)[Math.floor((numbers.length - 1) / 2)]!

const keepPoints = 100

/** What a website lists about its own past replaces what was noted here for that time. */
function addPoints(old: Point[], own: Point[], current?: Point) {
  const times = own.map(p => p.at).sort()
  const kept = old.filter(p => !times.length || p.at < times[0]! || p.at > times.at(-1)!)
  return [...kept, ...own, ...(current ? [current] : [])]
    .sort((a, b) => a.at.localeCompare(b.at))
    .filter((p, i, all) => i === 0 || p.rupees !== all[i - 1]!.rupees)
    .slice(-keepPoints)
}

/** Adds or updates each IPO by itself, so one refused IPO does not stop the others. Nothing is ever removed. */
export function merge(feed: Feed, inputs: IpoInput[], now: Date, savedGmp = new Map<string, SiteHistory[]>()) {
  const gmp = new Map<string, SiteHistory[]>()
  const ipos = [...feed.ipos]
  const history: History[] = []
  const results: Result[] = []
  for (const input of inputs) {
    try {
      const id = input.id ?? idFor(input.name)
      if (!id) throw new Error('the name has no English letters or numbers')
      const at = ipos.findIndex(ipo => ipo.id === id)
      const old = ipos[at]
      if (input.id && !old) throw new Error(`no saved IPO has the id "${input.id}". Check get_ipos, or leave id out to add it as new`)
      const before = gmp.get(id) ?? savedGmp.get(id) ?? []
      const { ipo, changes, sites } = apply(id, old, input, now, before)
      const newPoints = JSON.stringify(sites) !== JSON.stringify(before)
      if (newPoints) gmp.set(id, sites)
      if (old) ipos[at] = ipo
      else ipos.push(ipo)
      if (changes.length) history.push({ at: now.toISOString(), ipo: id, name: ipo.name, changes })
      results.push({ name: ipo.name, id, result: !old ? 'added' : changes.length || newPoints ? 'updated' : 'no change' })
    } catch (e) {
      results.push({ name: input.name, result: 'refused', why: (e as Error).message })
    }
  }
  return { feed: { updatedAt: now.toISOString(), ipos }, history, results, gmp }
}

function apply(id: string, old: Ipo | undefined, input: IpoInput, now: Date, savedSites: SiteHistory[]) {
  const sent = facts.filter(key => input[key] !== undefined)
  if (sent.length && !input.source) throw new Error('source is missing: send the page these facts were read from')

  const next = { ...old, id, name: old?.name ?? input.name } as Ipo
  for (const key of sent) Object.assign(next, { [key]: input[key] })
  const missing = required.filter(key => next[key] === undefined)
  if (missing.length) throw new Error(`a new IPO also needs: ${missing.join(', ')}`)
  if (next.priceLow > next.priceHigh) throw new Error('priceLow is above priceHigh')
  const dates = ['opens', 'closes', 'allotment', 'lists'] as const
  dates.forEach((key, i) => {
    const before = dates[i - 1]
    if (before && next[key] < next[before]) throw new Error(`${key} (${next[key]}) is before ${before} (${next[before]})`)
  })

  // Listing days are Indian days.
  const today = new Date(now.getTime() + 5.5 * 3_600_000).toISOString().slice(0, 10)
  if (input.listingPrice !== undefined && next.lists > today) throw new Error(`listingPrice was sent, but it lists on ${next.lists}`)

  const changes: Change[] = sent
    .filter(key => old?.[key] !== next[key])
    .map(key => ({ what: key, from: old?.[key] ?? null, to: next[key]!, source: (key === 'allotment' || key === 'lists' || key === 'listingPrice' ? input.listingSource : undefined) ?? input.source! }))

  for (const key of links) {
    const link = input[key]
    if (!link || link === old?.[key]) continue
    next[key] = link
    changes.push({ what: key, from: old?.[key] ?? null, to: link, source: link })
  }

  const check = (url: string, rupees: number, at: Date) => {
    if (at.getTime() > now.getTime() + 5 * 60_000) throw new Error(`a GMP time for ${site(url)} is in the future`)
    if (rupees <= -next.priceHigh) throw new Error(`GMP ${rupees} on ${site(url)} would make the share worth nothing`)
    return { rupees: Math.round(rupees * 100) / 100, at: at.toISOString() }
  }
  const sites = new Map(savedSites.map(s => [site(s.url), s]))
  const addSite = (url: string, own: Point[], current?: Point) => {
    const points = addPoints(sites.get(site(url))?.points ?? [], own, current)
    sites.set(site(url), { url, points })
    return points
  }
  for (const { url, points } of input.gmpHistory ?? []) addSite(url, points.map(p => check(url, p.rupees, new Date(p.at))))

  if (input.gmp) {
    const sources = input.gmp.sources.map(({ url, rupees, websiteTime }): Source => {
      const current = check(url, rupees, websiteTime ? new Date(websiteTime) : now)
      const was = addSite(url, [], current).findLast(p => p.rupees !== current.rupees)?.rupees
      return { url, rupees: current.rupees, seenAt: current.at, ...(was === undefined ? {} : { was }) }
    })
    const sites = sources.map(s => site(s.url))
    if (new Set(sites).size < sites.length) throw new Error('the same website is listed twice in gmp.sources')

    // The app shows a GMP as old from checkedAt, so a stale number on a website never looks new here.
    const checkedAt = sources.map(s => s.seenAt).sort().at(-1)!
    // A number over a day older than the newest one is still listed, but does not count.
    const fresh = sources.filter(s => Date.parse(checkedAt) - Date.parse(s.seenAt) <= 86_400_000)
    next.gmp = { rupees: middle(fresh.map(s => s.rupees)), checkedAt, sources }
    const before = new Map(old?.gmp?.sources.map(s => [site(s.url), s]))
    for (const s of sources) {
      const was = before.get(site(s.url))
      if (was?.rupees !== s.rupees) changes.push({ what: `GMP on ${site(s.url)}`, from: was?.rupees ?? null, to: s.rupees, source: s.url })
      before.delete(site(s.url))
    }
    for (const [name, s] of before) changes.push({ what: `GMP on ${name}`, from: s.rupees, to: null, source: s.url })
    if (old?.gmp?.rupees !== next.gmp.rupees) {
      changes.push({ what: 'GMP', from: old?.gmp?.rupees ?? null, to: next.gmp.rupees, source: fresh.find(s => s.rupees === next.gmp!.rupees)!.url })
    }
  }
  return { ipo: next, changes, sites: [...sites.values()] }
}
