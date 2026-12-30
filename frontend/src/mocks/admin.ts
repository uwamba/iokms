import { http, HttpResponse } from 'msw'
import { z } from 'zod'

import type { AuditEvent, ChainCheck } from '@/features/admin/api'
import { toTypeInput, typeErrors } from '@/features/admin/typeRules'
import { ITEM_STATUSES } from '@/features/items/api'
import { fieldDefinitionSchema, type KnowledgeType } from '@/features/types/api'

import { TRUST } from './ask'
import type { MockDb } from './db'
import { failure, notFound } from './responses'

/**
 * Admin endpoints of docs/api-contract.md: departments and types, the audit log with a real
 * (mock) hash chain, and analytics computed from the mock data.
 */

export const DEPARTMENTS = [
  { id: 'd-hr', name: 'Human Resources' },
  { id: 'd-it', name: 'Information Technology' },
  { id: 'd-fin', name: 'Finance' },
]

/** FNV-1a: a stand-in for SHA-256, enough to show how the chain detects changes. */
function hash(text: string): string {
  let h = 0x811c9dc5
  for (let i = 0; i < text.length; i++) {
    h ^= text.charCodeAt(i)
    h = Math.imul(h, 0x01000193) >>> 0
  }
  return h.toString(16).padStart(8, '0')
}

interface ChainedEvent extends AuditEvent {
  prevHash: string
  hash: string
}

const contentOf = (e: AuditEvent, prevHash: string) =>
  [e.sequence, e.occurredAt, e.actor, e.action, e.subject, e.requestId, prevHash].join('|')

const SEED_EVENTS: readonly [string, string | null, string, string][] = [
  ['u-carine', 'Carine Mukamana', 'ITEM_CREATED', 'item:i-leave'],
  ['u-carine', 'Carine Mukamana', 'ITEM_SUBMITTED', 'item:i-leave'],
  ['u-bob', 'Bob Mugisha', 'ITEM_APPROVED', 'item:i-leave'],
  ['system', null, 'FILE_INDEXED', 'file:leave-policy-2026.pdf'],
  ['u-eric', 'Eric Habimana', 'ITEM_CREATED', 'item:i-vpn'],
  ['u-bob', 'Bob Mugisha', 'ITEM_APPROVED', 'item:i-vpn'],
  ['u-alice', 'Alice Uwase', 'QUESTION_ASKED', 'question:q-101'],
  ['u-diane', 'Diane Ingabire', 'TYPE_CHANGED', 'type:t-dr'],
  ['u-eric', 'Eric Habimana', 'ITEM_CREATED', 'item:i-mail'],
  ['u-eric', 'Eric Habimana', 'ITEM_SUBMITTED', 'item:i-mail'],
  ['system', null, 'ITEM_MARKED_DUE', 'item:i-vpn'],
  ['u-alice', 'Alice Uwase', 'QUESTION_ASKED', 'question:q-102'],
  ['u-carine', 'Carine Mukamana', 'ITEM_CREATED', 'item:i-remote'],
  ['u-alice', 'Alice Uwase', 'QUESTION_ASKED', 'question:q-103'],
]

/** Builds a valid chain, then changes one event without fixing its hash (tampering). */
export function createAuditLog(tamperAt: number | null = 9): ChainedEvent[] {
  const start = Date.parse('2026-11-02T09:30:00Z')
  const events: ChainedEvent[] = []
  let prevHash = ''
  SEED_EVENTS.forEach(([actor, actorName, action, subject], index) => {
    const event: AuditEvent = {
      sequence: index + 1,
      occurredAt: new Date(start + index * 4.3 * 86_400_000).toISOString(),
      actor,
      actorName,
      action,
      subject,
      requestId: actor === 'system' ? '' : `req-${(4096 + index * 37).toString(16)}`,
    }
    const h = hash(contentOf(event, prevHash))
    events.push({ ...event, prevHash, hash: h })
    prevHash = h
  })
  const victim = tamperAt === null ? undefined : events[tamperAt - 1]
  if (victim) victim.subject = 'item:i-secret' // changed after it was written
  return events
}

/** The domain's ChainVerifier: sequence, link and hash, stopping at the first break. */
export function verifyChain(events: readonly ChainedEvent[]): ChainCheck {
  let prev: ChainedEvent | undefined
  for (const [index, event] of events.entries()) {
    const broken = (reason: ChainCheck['reason']): ChainCheck => ({
      eventsChecked: index + 1,
      intact: false,
      firstBreakAt: event.sequence,
      reason,
    })
    if (event.sequence !== (prev ? prev.sequence + 1 : 1)) return broken('SEQUENCE_GAP')
    if (event.prevHash !== (prev?.hash ?? '')) return broken('BROKEN_LINK')
    if (event.hash !== hash(contentOf(event, event.prevHash))) return broken('HASH_MISMATCH')
    prev = event
  }
  return { eventsChecked: events.length, intact: true, firstBreakAt: 0, reason: null }
}

const typeInputSchema = z.object({
  name: z.string(),
  reviewCycleDays: z.number(),
  fields: z.array(fieldDefinitionSchema),
})

function invalidType(body: z.infer<typeof typeInputSchema>) {
  const errors = typeErrors({
    name: body.name,
    reviewCycleDays: String(body.reviewCycleDays),
    fields: body.fields.map((field) => ({ ...field, locked: false })),
  })
  return errors.length > 0
    ? failure(422, { code: 'FIELD_INVALID', message: 'The type is not valid.', details: errors })
    : null
}

const DAY_MS = 86_400_000

export function createAdminHandlers(db: MockDb, auditLog = createAuditLog()) {
  let typeCounter = 0

  return [
    http.get('*/api/departments', () =>
      HttpResponse.json(
        DEPARTMENTS.map((department) => ({
          ...department,
          typeCount: db.types.filter((type) => type.departmentId === department.id).length,
        })),
      ),
    ),

    http.post('*/api/departments/:id/types', async ({ params, request }) => {
      if (!DEPARTMENTS.some((department) => department.id === params.id)) return notFound()
      const body = typeInputSchema.parse(await request.json())
      const problem = invalidType(body)
      if (problem) return problem
      typeCounter += 1
      const type: KnowledgeType = {
        id: `t-new-${typeCounter}`,
        departmentId: String(params.id),
        ...toTypeInput({
          name: body.name,
          reviewCycleDays: String(body.reviewCycleDays),
          fields: body.fields.map((field) => ({ ...field, locked: false })),
        }),
      }
      db.types.push(type)
      return HttpResponse.json(type, { status: 201 })
    }),

    http.put('*/api/types/:id', async ({ params, request }) => {
      const index = db.types.findIndex((type) => type.id === params.id)
      const current = db.types[index]
      if (!current) return notFound()
      const body = typeInputSchema.parse(await request.json())
      const problem = invalidType(body)
      if (problem) return problem
      const updated: KnowledgeType = { ...current, ...body }
      db.types[index] = updated
      return HttpResponse.json(updated)
    }),

    http.get('*/api/audit/check', () => HttpResponse.json(verifyChain(auditLog))),

    http.get('*/api/audit', ({ request }) => {
      const url = new URL(request.url)
      const action = url.searchParams.get('action') ?? ''
      const page = Number(url.searchParams.get('page') ?? '0')
      const size = Number(url.searchParams.get('size') ?? '50')
      const matching = auditLog
        .filter((event) => !action || event.action === action)
        .sort((a, b) => b.sequence - a.sequence)
      const events = matching.slice(page * size, page * size + size).map((event): AuditEvent => ({
        sequence: event.sequence,
        occurredAt: event.occurredAt,
        actor: event.actor,
        actorName: event.actorName,
        action: event.action,
        subject: event.subject,
        requestId: event.requestId,
      }))
      return HttpResponse.json({ events, total: matching.length })
    }),

    http.get('*/api/analytics', ({ request }) => {
      const days = Number(new URL(request.url).searchParams.get('days') ?? '30')
      const today = new Date()
      const questionsPerDay = Array.from({ length: days }, (_, i) => {
        const date = new Date(today.getTime() - (days - 1 - i) * DAY_MS)
        const weekend = date.getDay() === 0 || date.getDay() === 6
        const wave = Math.round(9 + 6 * Math.sin(i / 2.3) + (i % 5))
        return {
          date: date.toISOString().slice(0, 10),
          count: weekend ? Math.round(wave / 4) : wave,
        }
      })
      const asked = questionsPerDay.reduce((sum, day) => sum + day.count, 0)
      const failed = Math.round(asked * 0.015)
      const nothingFound = Math.round(asked * 0.09)

      const items = [...db.items.values()]
      const itemsByStatus = Object.fromEntries(
        ITEM_STATUSES.map((status) => [
          status,
          items.filter((item) => item.status === status).length,
        ]),
      )
      const published = items.filter(
        (item) => item.publishedNumber > 0 && item.status !== 'ARCHIVED',
      )
      const trustBadges = { HIGH: 0, MEDIUM: 0, LOW: 0 }
      published.forEach((item) => {
        trustBadges[TRUST[item.id]?.badge ?? 'MEDIUM'] += 1
      })
      const overdueItems = items
        .filter((item) => item.status === 'DUE_FOR_REVIEW')
        .map((item) => {
          const cycle = db.types.find((type) => type.id === item.typeId)?.reviewCycleDays ?? 180
          const due = new Date(Date.parse(item.updatedAt) + cycle * DAY_MS)
          return {
            id: item.id,
            title: item.title,
            ownerName: item.ownerName,
            dueSince: due.toISOString().slice(0, 10),
            daysOverdue: Math.max(0, Math.floor((today.getTime() - due.getTime()) / DAY_MS)),
          }
        })

      return HttpResponse.json({
        periodDays: days,
        questionsPerDay,
        outcomes: { answered: asked - failed - nothingFound, nothingFound, failed },
        itemsByStatus,
        trustBadges,
        overdueItems,
      })
    }),
  ]
}
