import { http, HttpResponse } from 'msw'

import { PIPELINE_STEPS, type IngestionJob } from '@/features/ingestion/api'
import { fileViolation } from '@/features/ingestion/fileRules'

import type { MockDb } from './db'
import { failure, notFound } from './responses'

/**
 * A fake worker: each time the client checks an item's jobs, every active job moves one step.
 * A file whose name contains "fail" fails at "Extract text" on each attempt, is retried, and
 * ends in the dead-letter queue, as the real worker does (spec D3 §3).
 */
export const MOCK_MAX_ATTEMPTS = 3
const FAILING_STEP = 'PARSE'

export function advance(job: IngestionJob, now: string): IngestionJob {
  const failing = job.fileName.toLowerCase().includes('fail')
  const next = { ...job, updatedAt: now }
  switch (job.status) {
    case 'QUEUED':
      return { ...next, status: 'RUNNING', step: 'FETCH', attempts: job.attempts + 1 }
    case 'FAILED':
      // A retry runs the whole pipeline again; each step is safe to repeat.
      return { ...next, status: 'RUNNING', step: 'FETCH', error: null, attempts: job.attempts + 1 }
    case 'RUNNING': {
      const index = job.step ? PIPELINE_STEPS.indexOf(job.step) : -1
      const step = PIPELINE_STEPS[index + 1]
      if (failing && step === FAILING_STEP) {
        const error = 'The text could not be read from this file.'
        const status = job.attempts >= job.maxAttempts ? 'DEAD_LETTER' : 'FAILED'
        return { ...next, status, step, error }
      }
      if (!step) {
        return {
          ...next,
          status: 'SUCCEEDED',
          chunkCount: Math.max(1, Math.round(job.sizeBytes / 800)),
        }
      }
      return { ...next, step }
    }
    case 'SUCCEEDED':
    case 'DEAD_LETTER':
      return job
  }
}

export function createIngestionHandlers(db: MockDb) {
  return [
    http.post('*/api/items/:id/files', async ({ params, request }) => {
      const item = typeof params.id === 'string' ? db.items.get(params.id) : undefined
      if (!item) return notFound()
      if (item.status === 'ARCHIVED') {
        return failure(409, {
          code: 'ILLEGAL_TRANSITION',
          message: 'An archived item cannot get new files.',
        })
      }
      const file = (await request.formData()).get('file')
      if (!(file instanceof File)) {
        return failure(422, {
          code: 'FIELD_INVALID',
          message: 'No file was sent.',
          details: [{ field: 'file', reason: 'is required' }],
        })
      }
      const reason = fileViolation(file)
      if (reason) {
        return failure(422, {
          code: 'FIELD_INVALID',
          message: 'The file was refused.',
          details: [{ field: 'file', reason }],
        })
      }
      const now = new Date().toISOString()
      const job: IngestionJob = {
        id: db.nextJobId(),
        itemId: item.id,
        fileName: file.name,
        sizeBytes: file.size,
        status: 'QUEUED',
        step: null,
        attempts: 0,
        maxAttempts: MOCK_MAX_ATTEMPTS,
        error: null,
        chunkCount: null,
        createdAt: now,
        updatedAt: now,
      }
      db.jobs.set(job.id, job)
      return HttpResponse.json(
        { jobId: job.id, fileId: `f-${job.id}`, fileName: file.name },
        { status: 202, headers: { Location: `/api/ingestions/${job.id}` } },
      )
    }),

    http.get('*/api/items/:id/ingestions', ({ params }) => {
      if (typeof params.id !== 'string' || !db.items.has(params.id)) return notFound()
      const now = new Date().toISOString()
      const jobs = [...db.jobs.values()]
        .filter((job) => job.itemId === params.id)
        .map((job) => {
          const moved = advance(job, now)
          db.jobs.set(job.id, moved)
          return moved
        })
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      return HttpResponse.json(jobs)
    }),

    http.get('*/api/ingestions/:jobId', ({ params }) => {
      const job = typeof params.jobId === 'string' ? db.jobs.get(params.jobId) : undefined
      return job ? HttpResponse.json(job) : notFound()
    }),
  ]
}
