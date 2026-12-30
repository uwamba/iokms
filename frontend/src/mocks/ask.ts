import { delay, http, HttpResponse } from 'msw'

import type { DoneEvent, Passage, Trust } from '@/features/ask/api'

import type { MockDb, StoredItem } from './db'
import { failure } from './responses'

/**
 * A fake assistant for POST /api/ask that follows the stream of spec D6 §2:
 * sources first, then tokens, then done. Only published versions are searched (D2 §2).
 * Words in the question that steer the mock:
 *   - "invent": the answer also cites [9], which the answer check removes;
 *   - "crash":  the model fails after a few words (an error event);
 *   - anything that matches no published item: an empty sources event, and no model call.
 */

export interface AskMockOptions {
  /** Pause between events, so the browser shows the streaming; 0 in tests. */
  readonly tokenDelayMs: number
}

export const TRUST: Readonly<Record<string, Trust>> = {
  'i-leave': {
    value: 0.86,
    badge: 'HIGH',
    factors: [
      { kind: 'FRESHNESS', score: 0.85, explanation: 'confirmed 57 days ago, cycle 365 days' },
      { kind: 'VERIFICATION', score: 1, explanation: 'approved and published' },
      { kind: 'SOURCE_AUTHORITY', score: 1, explanation: 'HR owner writing HR policy' },
      { kind: 'USAGE_FEEDBACK', score: 0.6, explanation: '5 helpful votes, 2 not helpful' },
      { kind: 'COMPLETENESS', score: 0.67, explanation: '2 of 3 fields filled in' },
    ],
  },
  'i-vpn': {
    value: 0.38,
    badge: 'LOW',
    factors: [
      { kind: 'FRESHNESS', score: 0, explanation: 'overdue by 115 days, cycle 180 days' },
      { kind: 'VERIFICATION', score: 0.5, explanation: 'approved, but due for review' },
      { kind: 'SOURCE_AUTHORITY', score: 0.75, explanation: 'IT owner, outside their team' },
      { kind: 'USAGE_FEEDBACK', score: 0.5, explanation: 'no votes yet' },
      { kind: 'COMPLETENESS', score: 0.67, explanation: '2 of 3 fields filled in' },
    ],
  },
}

const DEFAULT_TRUST: Trust = {
  value: 0.6,
  badge: 'MEDIUM',
  factors: [
    { kind: 'FRESHNESS', score: 1, explanation: 'published recently' },
    { kind: 'VERIFICATION', score: 1, explanation: 'approved and published' },
    { kind: 'SOURCE_AUTHORITY', score: 0.5, explanation: 'owner role not checked yet' },
    { kind: 'USAGE_FEEDBACK', score: 0.5, explanation: 'no votes yet' },
    { kind: 'COMPLETENESS', score: 0, explanation: 'not scored yet' },
  ],
}

const STOP_WORDS = new Set([
  'what',
  'when',
  'where',
  'which',
  'with',
  'about',
  'does',
  'have',
  'from',
  'that',
  'this',
  'there',
  'their',
  'many',
  'much',
  'should',
  'invent',
  'crash',
])

const words = (text: string) =>
  text
    .toLowerCase()
    .split(/[^\p{L}\p{N}]+/u)
    .filter((word) => word.length >= 3 && !STOP_WORDS.has(word))

function search(db: MockDb, question: string): { item: StoredItem; score: number }[] {
  const wanted = new Set(words(question))
  return [...db.items.values()]
    .filter((item) => item.publishedNumber > 0) // only the live version is searchable
    .map((item) => {
      const version = item.versions[item.publishedNumber - 1]
      const text = [
        item.title,
        version?.content ?? '',
        ...Object.values(version?.fieldValues ?? {}),
      ].join(' ')
      const found = words(text).filter((word) => wanted.has(word))
      return { item, score: new Set(found).size }
    })
    .filter((hit) => hit.score > 0)
    .sort((a, b) => b.score - a.score)
    .slice(0, 3)
}

function toPassage(item: StoredItem, score: number, maxScore: number): Passage {
  const version = item.versions[item.publishedNumber - 1]
  return {
    id: `p-${item.id}-v${item.publishedNumber}`,
    itemId: item.id,
    itemTitle: item.title,
    versionNumber: item.publishedNumber,
    excerpt: version?.content ?? '',
    score: Math.round((score / maxScore) * 100) / 100,
    trust: TRUST[item.id] ?? DEFAULT_TRUST,
  }
}

const sse = (event: string, data: unknown) => `event: ${event}\ndata: ${JSON.stringify(data)}\n\n`

export function createAskHandler(db: MockDb, options: AskMockOptions = { tokenDelayMs: 0 }) {
  return http.post('*/api/ask', async ({ request }) => {
    const body = (await request.json().catch(() => null)) as { question?: unknown } | null
    const question = typeof body?.question === 'string' ? body.question.trim() : ''
    if (!question) {
      return failure(422, {
        code: 'FIELD_INVALID',
        message: 'Please type a question.',
        details: [{ field: 'question', reason: 'is required' }],
      })
    }

    const hits = search(db, question)
    const maxScore = Math.max(1, ...hits.map((hit) => hit.score))
    const passages = hits.map((hit) => toPassage(hit.item, hit.score, maxScore))
    const invent = /\binvent\b/i.test(question)
    const crash = /\bcrash\b/i.test(question)

    const answer = passages
      .map((passage, index) => `${passage.excerpt.replace(/\.$/, '')} [${index + 1}].`)
      .join(' ')
      .concat(
        invent && passages.length > 0 ? ' Staff may also carry over all unused days [9].' : '',
      )
    const tokens = answer.match(/\S+\s*/g) ?? []

    const done: DoneEvent = {
      citations: passages.map((passage) => passage.id),
      removedCitations: invent && passages.length > 0 ? 1 : 0,
      warnings: passages
        .filter((passage) => passage.trust.badge === 'LOW')
        .map(
          (passage) =>
            `“${passage.itemTitle}” has low trust (${passage.trust.factors[0]?.explanation ?? 'see its factors'}). Check it before relying on it.`,
        ),
    }

    const encoder = new TextEncoder()
    const pause = () => (options.tokenDelayMs > 0 ? delay(options.tokenDelayMs) : Promise.resolve())
    const stream = new ReadableStream<Uint8Array>({
      async start(controller) {
        const send = (text: string) => {
          controller.enqueue(encoder.encode(text))
        }
        try {
          send(': connected\n\n')
          await pause()
          send(sse('sources', { passages }))
          if (passages.length > 0) {
            for (const [index, token] of tokens.entries()) {
              if (crash && index === 3) {
                send(
                  sse('error', {
                    code: 'MODEL_UNAVAILABLE',
                    message: 'The language model stopped answering.',
                    requestId: 'mock-ask-1',
                  }),
                )
                controller.close()
                return
              }
              await pause()
              send(sse('token', { text: token }))
            }
          }
          await pause()
          send(sse('done', done))
          controller.close()
        } catch {
          // The client went away (Stop); nothing to do.
        }
      },
    })

    return new HttpResponse(stream, {
      headers: { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache' },
    })
  })
}
