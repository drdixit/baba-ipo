import { McpServer } from '@modelcontextprotocol/server'
import { serveStdio } from '@modelcontextprotocol/server/stdio'
import * as z from 'zod'
import { check } from './check.ts'
import { IpoInput } from './ipo.ts'
import { db, readFeed, readHistory, save } from './store.ts'

const text = (value: unknown) => ({ content: [{ type: 'text' as const, text: JSON.stringify(value, null, 1) }] })
const daysAgo = (days: number) => new Date(Date.now() - days * 86_400_000).toISOString().slice(0, 10)

serveStdio(() => {
  const server = new McpServer(
    { name: 'baba-ipo', version: '1.0.0' },
    {
      instructions:
        'Saves Indian IPOs to the BABA IPO app. What you save is public at once. Send only what you read on a page during this run, never from memory, and never guess. If you are not sure, do not send it: the old value stays. To update the app, call check_websites.',
    },
  )

  server.registerTool(
    'get_ipos',
    {
      title: 'See saved IPOs',
      description: 'The IPOs in the app now, with their ids. Leaves out those that listed more than 7 days ago unless all is true.',
      inputSchema: z.strictObject({ all: z.boolean().default(false) }),
      annotations: { readOnlyHint: true, openWorldHint: false },
    },
    async ({ all }) => {
      const feed = await readFeed()
      return text(all ? feed : { ...feed, ipos: feed.ipos.filter(ipo => ipo.lists >= daysAgo(7)) })
    },
  )

  server.registerTool(
    'check_websites',
    {
      title: 'Check every website and save',
      description:
        'The normal way to update the app. Reads NSE and the GMP websites itself, compares them, and saves only what passes every check. Two websites need a real browser: pass the lines their page scripts print, copied exactly. Never write, fix or complete a line yourself: leave a list out if you could not read it. Returns what was saved and notes about anything uncertain.',
      inputSchema: z.strictObject({
        greyMarketPremium: z.array(z.string().max(300)).max(200).default([]).describe('Lines from greymarketpremium.com: name|issue price|GMP|estimated listing|page|check number'),
        bse: z.array(z.string().max(300)).max(200).default([]).describe('Lines from bseindia.com: id|number|type|status|board|price|opens|closes|lot|name|check number'),
      }),
      annotations: { readOnlyHint: false, destructiveHint: false, idempotentHint: true, openWorldHint: true },
    },
    async ({ greyMarketPremium, bse }) => {
      const { inputs, notes, checked, enough } = await check(await readFeed(), bse, greyMarketPremium, new Date())
      // Without any GMP website, old numbers must not look freshly checked.
      if (!enough) return { ...text({ saved: 'nothing: no GMP website could be read', notes }), isError: true }
      const results = await save(inputs.map(input => IpoInput.parse(input)))
      return text({
        checked,
        added: results.filter(r => r.result === 'added').map(r => r.name),
        updated: results.filter(r => r.result === 'updated').map(r => r.name),
        refused: results.filter(r => r.result === 'refused'),
        notes,
      })
    },
  )

  server.registerTool(
    'save_ipos',
    {
      title: 'Add or update IPOs',
      description:
        'For a correction the owner asked for in a chat. Use check_websites for everything else, and never this one in a scheduled run. Adds new IPOs and updates saved ones. Everything that changes is kept in the history. Each IPO is saved or refused by itself: read the result, and fix a refused one only with facts you really found. The app shows the middle GMP of the websites you send, and every older number under GMP history. After a full check that found nothing to change, call it with an empty list so the app knows the data was checked.',
      inputSchema: z.strictObject({ ipos: z.array(IpoInput).max(100) }),
      annotations: { readOnlyHint: false, destructiveHint: false, idempotentHint: true, openWorldHint: false },
    },
    async ({ ipos }) => text(await save(ipos)),
  )

  server.registerTool(
    'get_history',
    {
      title: 'See what changed',
      description: 'Every saved change of one IPO, newest first: old value, new value, time and website.',
      inputSchema: z.strictObject({ id: z.string().describe('From get_ipos'), limit: z.number().int().min(1).max(500).default(50) }),
      annotations: { readOnlyHint: true, openWorldHint: false },
    },
    async ({ id, limit }) => text(await readHistory(id, limit)),
  )

  server.server.onclose = () => void db.terminate()
  return server
})
