import { describe, expect, it } from 'vitest'

import { isActive, type IngestionJob } from './api'
import { describeJob } from './describeJob'

const job = (overrides: Partial<IngestionJob>): IngestionJob => ({
  id: 'j',
  itemId: 'i',
  fileName: 'a.pdf',
  sizeBytes: 10,
  status: 'QUEUED',
  step: null,
  attempts: 0,
  maxAttempts: 5,
  error: null,
  chunkCount: null,
  createdAt: '',
  updatedAt: '',
  ...overrides,
})

const states = (value: IngestionJob) => describeJob(value).steps.map((step) => step.state)

describe('describeJob', () => {
  it('queued: every step still to do', () => {
    const description = describeJob(job({}))
    expect(description).toMatchObject({ badge: 'Queued', message: 'Waiting in the queue.' })
    expect(states(job({}))).toEqual(Array(6).fill('pending'))
  })

  it('running: earlier steps done, the current one marked', () => {
    const running = job({ status: 'RUNNING', step: 'CHUNK', attempts: 1 })
    expect(describeJob(running)).toMatchObject({
      badge: 'Processing',
      message: 'Step 4 of 6: Split into passages.',
    })
    expect(states(running)).toEqual(['done', 'done', 'done', 'current', 'pending', 'pending'])
  })

  it('succeeded: all steps done and the passage count', () => {
    const done = job({ status: 'SUCCEEDED', step: 'INDEX', chunkCount: 14 })
    expect(describeJob(done).message).toMatch(/^Done: 14 passages indexed\./)
    expect(states(done)).toEqual(Array(6).fill('done'))
  })

  it('failed: says which attempt failed where, and that it will retry', () => {
    const failed = job({ status: 'FAILED', step: 'EMBED', attempts: 2, error: 'Model is down' })
    expect(describeJob(failed)).toMatchObject({
      badge: 'Retrying',
      message:
        'Attempt 2 of 5 failed at “Make vectors”: Model is down. It will be retried shortly.',
    })
    expect(states(failed)[4]).toBe('failed')
  })

  it('does not double the full stop of a server message', () => {
    const failed = job({ status: 'FAILED', step: 'PARSE', attempts: 1, error: 'Unreadable file. ' })
    expect(describeJob(failed).message).toContain('“Extract text”: Unreadable file. It will')
  })

  it('dead letter: stopped, administrator told, file kept', () => {
    const dead = job({ status: 'DEAD_LETTER', step: 'PARSE', attempts: 5, error: null })
    expect(describeJob(dead)).toMatchObject({
      badge: 'Needs an administrator',
      message:
        'Stopped after 5 attempts at “Extract text”. An administrator has been notified; the original file is kept.',
    })
  })
})

describe('isActive', () => {
  it.each([
    ['QUEUED', true],
    ['RUNNING', true],
    ['FAILED', true],
    ['SUCCEEDED', false],
    ['DEAD_LETTER', false],
  ] as const)('%s → %s', (status, expected) => {
    expect(isActive(job({ status }))).toBe(expected)
  })
})
