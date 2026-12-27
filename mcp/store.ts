import { existsSync } from 'node:fs'
import { Firestore } from '@google-cloud/firestore'
import { merge, type Feed, type History, type IpoInput } from './ipo.ts'

const key = process.env.GOOGLE_APPLICATION_CREDENTIALS
if (!process.env.FIRESTORE_EMULATOR_HOST && !(key && existsSync(key))) {
  console.error('GOOGLE_APPLICATION_CREDENTIALS must name the Firebase key file')
  process.exit(1)
}

/** Signs in with the key file named in GOOGLE_APPLICATION_CREDENTIALS. */
export const db = new Firestore({ projectId: process.env.BABA_IPO_PROJECT ?? 'baba-ipo' })
const feedDoc = db.doc('app/feed')
/** Private: the rules let nobody but this server read it. */
const historyDocs = db.collection('history')

const asFeed = (data: unknown) => (data as Feed | undefined) ?? { updatedAt: '', ipos: [] }

export const readFeed = async () => asFeed((await feedDoc.get()).data())

/** The list and its history are saved together, or not at all. */
export const save = (inputs: IpoInput[]) =>
  db.runTransaction(async tx => {
    const { feed, history, results } = merge(asFeed((await tx.get(feedDoc)).data()), inputs, new Date())
    // Refusing everything must not make old data look freshly checked.
    if (!inputs.length || results.some(r => r.result !== 'refused')) tx.set(feedDoc, feed)
    for (const entry of history) tx.create(historyDocs.doc(), entry)
    return results
  })

/** Newest first. */
export async function readHistory(ipo: string, limit: number) {
  const found = await historyDocs.where('ipo', '==', ipo).get()
  return found.docs.map(d => d.data() as History).sort((a, b) => b.at.localeCompare(a.at)).slice(0, limit)
}
