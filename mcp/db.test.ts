// Runs the real server against a throwaway database on this computer: npm run test:db
import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { createInterface } from 'node:readline'
import { test } from 'node:test'

const local = process.env.FIRESTORE_EMULATOR_HOST

test('an AI can save, read back and see the history, and the app cannot read the history', { skip: !local, timeout: 60_000 }, async () => {
  const child = spawn(process.execPath, ['server.ts'], { stdio: ['pipe', 'pipe', 'inherit'] })
  const lines = createInterface({ input: child.stdout })[Symbol.asyncIterator]()
  let id = 0
  const send = (message: object) => child.stdin.write(JSON.stringify({ jsonrpc: '2.0', ...message }) + '\n')
  const ask = async (method: string, params: object) => {
    send({ id: ++id, method, params })
    return JSON.parse((await lines.next()).value!).result
  }
  const call = async (name: string, args: object) => {
    const result = await ask('tools/call', { name, arguments: args })
    return result.isError ? result : JSON.parse(result.content[0].text)
  }
  await ask('initialize', { protocolVersion: '2025-06-18', capabilities: {}, clientInfo: { name: 'test', version: '1' } })
  send({ method: 'notifications/initialized' })
  assert.deepEqual((await ask('tools/list', {})).tools.map((t: { name: string }) => t.name), ['get_ipos', 'check_websites', 'save_ipos', 'get_history'])

  const page = 'https://example.com/ipo'
  const far = { opens: '2099-01-05', closes: '2099-01-07', allotment: '2099-01-08', lists: '2099-01-12' }
  const ipo = { name: 'Test Company', board: 'SME', priceLow: 60, priceHigh: 63, lotSize: 2000, minLots: 2, ...far, source: page }
  assert.equal((await call('save_ipos', { ipos: [{ ...ipo, gmp: { sources: [{ url: page, rupees: 5 }] } }] }))[0].result, 'added')
  assert.equal((await call('save_ipos', { ipos: [{ name: 'Test Company', gmp: { sources: [{ url: page, rupees: 7.5 }] } }] }))[0].result, 'updated')
  assert.equal((await call('get_ipos', {})).ipos[0].gmp.rupees, 7.5)
  const history = await call('get_history', { id: 'test-company' })
  assert.deepEqual(history.map((h: { changes: { what: string; to: unknown }[] }) => h.changes.find(c => c.what === 'GMP')!.to), [7.5, 5])
  assert.equal((await call('save_ipos', { ipos: [{ ...ipo, opens: 'soon' }] })).isError, true)

  // The app and the public go through the rules; this server does not.
  const open = (path: string) => fetch(`http://${local}/v1/projects/${process.env.BABA_IPO_PROJECT}/databases/(default)/documents/${path}`)
  assert.equal((await open('app/feed')).status, 200)
  assert.equal((await open('history')).status, 403)
  const points = (await (await open('gmp/test-company')).json()).fields.sites.arrayValue.values[0].mapValue.fields.points.arrayValue.values
  assert.equal(points.length, 2)
  assert.equal((await open('gmp')).status, 403)

  child.stdin.end()
  assert.equal(await new Promise(done => child.once('exit', done)), 0)
})
