import { http, HttpResponse } from 'msw'
import { z } from 'zod'

import type { FieldError } from '@/api/ApiError'
import { viewerFromToken } from '@/app/auth/viewer'
import { policySchema, type ItemStatus } from '@/features/items/api'
import { fieldErrors, givenValues } from '@/features/types/fieldRules'

import { toDetail, toSummary, type MockDb, type StoredItem } from './db'
import { createAdminHandlers } from './admin'
import { createAskHandler, type AskMockOptions } from './ask'
import { createIngestionHandlers } from './ingestion'
import { failure, notFound } from './responses'

/**
 * An in-memory API that follows docs/api-contract.md and the backend's lifecycle rules.
 * Used by the tests, and by `npm run dev:mock` until the backend serves the real API.
 */

const itemInputSchema = z.object({
  title: z.string(),
  content: z.string(),
  fieldValues: z.record(z.string(), z.string()),
  policy: policySchema,
})

const refused = (status: ItemStatus, action: string) =>
  failure(409, {
    code: 'ILLEGAL_TRANSITION',
    message: `An item that is ${status} cannot ${action}.`,
  })

/** The caller, from the (unchecked) token: enough for a mock. */
function caller(request: Request) {
  const token = request.headers.get('Authorization')?.replace(/^Bearer /, '')
  const viewer = viewerFromToken(token)
  let name = 'Signed-in user'
  let username = 'user'
  try {
    const part = token?.split('.')[1] ?? ''
    const claims = JSON.parse(atob(part.replace(/-/g, '+').replace(/_/g, '/'))) as Record<
      string,
      unknown
    >
    if (typeof claims.name === 'string') name = claims.name
    if (typeof claims.preferred_username === 'string') username = claims.preferred_username
  } catch {
    // Not a JWT: keep the defaults.
  }
  return { ...viewer, userId: viewer.userId || 'u-anonymous', name, username }
}

/** Title and type field checks, as the backend's use case runs them before saving. */
function validationErrors(
  db: MockDb,
  typeId: string,
  title: string,
  values: Record<string, string>,
) {
  const type = db.types.find((candidate) => candidate.id === typeId)
  const errors: FieldError[] = []
  if (!title.trim()) errors.push({ field: 'title', reason: 'is required' })
  if (type) errors.push(...fieldErrors(type, givenValues(values)))
  return errors
}

const invalid = (details: FieldError[]) =>
  failure(422, { code: 'FIELD_INVALID', message: 'Some field values are not valid.', details })

/** The backend's state table (knowledge/domain/*State). */
const TRANSITIONS: Readonly<Record<string, Partial<Record<ItemStatus, ItemStatus>>>> = {
  submit: { DRAFT: 'IN_REVIEW' },
  approve: { IN_REVIEW: 'PUBLISHED' },
  reject: { IN_REVIEW: 'DRAFT' },
}

function touch(item: StoredItem) {
  item.revision += 1
  item.updatedAt = new Date().toISOString()
}

export function createHandlers(db: MockDb, askOptions?: AskMockOptions) {
  const find = (id: unknown) => (typeof id === 'string' ? db.items.get(id) : undefined)

  return [
    // First, so the generic POST /items/:id/:action below does not catch /files.
    ...createIngestionHandlers(db),
    createAskHandler(db, askOptions),
    ...createAdminHandlers(db),

    http.get('*/api/me', ({ request }) => {
      const user = caller(request)
      return HttpResponse.json({
        id: user.userId,
        username: user.username,
        displayName: user.name,
        department: 'Human Resources',
        roles: user.roles,
        clearance: 'CONFIDENTIAL',
      })
    }),

    http.get('*/api/types', () => HttpResponse.json(db.types)),

    http.get('*/api/items', ({ request }) => {
      const url = new URL(request.url)
      const status = url.searchParams.get('status')
      const page = Number(url.searchParams.get('page') ?? '0')
      const size = Number(url.searchParams.get('size') ?? '20')
      const matching = [...db.items.values()]
        .filter((item) => !status || item.status === status)
        .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      const items = matching
        .slice(page * size, page * size + size)
        .map((item) => toSummary(db, item))
      return HttpResponse.json({ items, total: matching.length })
    }),

    http.get('*/api/reviews', () => {
      const items = [...db.items.values()]
        .filter((item) => item.status === 'IN_REVIEW')
        .map((item) => toSummary(db, item))
      return HttpResponse.json({ items, total: items.length })
    }),

    http.get('*/api/items/:id', ({ params }) => {
      const item = find(params.id)
      return item ? HttpResponse.json(toDetail(db, item)) : notFound()
    }),

    http.post('*/api/items', async ({ request }) => {
      const body = itemInputSchema.extend({ typeId: z.string() }).parse(await request.json())
      if (!db.types.some((type) => type.id === body.typeId)) {
        return invalid([{ field: 'typeId', reason: 'is not a known type' }])
      }
      const errors = validationErrors(db, body.typeId, body.title, body.fieldValues)
      if (errors.length > 0) return invalid(errors)

      const user = caller(request)
      const item: StoredItem = {
        id: db.nextId(),
        title: body.title.trim(),
        typeId: body.typeId,
        ownerId: user.userId,
        ownerName: user.name,
        status: 'DRAFT',
        policy: body.policy,
        versions: [
          { number: 1, content: body.content, fieldValues: givenValues(body.fieldValues) },
        ],
        publishedNumber: 0,
        revision: 0,
        updatedAt: '',
      }
      touch(item)
      db.items.set(item.id, item)
      return HttpResponse.json(toDetail(db, item), { status: 201 })
    }),

    http.put('*/api/items/:id', async ({ params, request }) => {
      const item = find(params.id)
      if (!item) return notFound()
      const body = itemInputSchema.extend({ revision: z.number() }).parse(await request.json())
      if (body.revision !== item.revision) {
        return failure(409, {
          code: 'STALE_ITEM',
          message: 'Someone else changed this item. Reload it and try again.',
        })
      }
      if (item.status !== 'DRAFT' && item.status !== 'PUBLISHED') {
        return refused(item.status, 'be edited')
      }
      const errors = validationErrors(db, item.typeId, body.title, body.fieldValues)
      if (errors.length > 0) return invalid(errors)

      const latest = item.versions.at(-1)?.number ?? 0
      const next = {
        number: item.status === 'DRAFT' ? latest : latest + 1,
        content: body.content,
        fieldValues: givenValues(body.fieldValues),
      }
      if (item.status === 'DRAFT') item.versions[item.versions.length - 1] = next
      else item.versions.push(next)
      item.title = body.title.trim()
      item.policy = body.policy
      item.status = 'DRAFT'
      touch(item)
      return HttpResponse.json(toDetail(db, item))
    }),

    http.post('*/api/items/:id/:action', ({ params }) => {
      const item = find(params.id)
      if (!item) return notFound()
      const action = String(params.action)
      const target = TRANSITIONS[action]?.[item.status]
      if (!target) return refused(item.status, action)
      if (action === 'approve') item.publishedNumber = item.versions.at(-1)?.number ?? 0
      item.status = target
      touch(item)
      return HttpResponse.json(toDetail(db, item))
    }),
  ]
}
