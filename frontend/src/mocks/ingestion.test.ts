import { describe, expect, it } from 'vitest'

import type { IngestionJob } from '@/features/ingestion/api'

import { advance, MOCK_MAX_ATTEMPTS } from './ingestion'

const queued = (fileName: string): IngestionJob => ({
  id: 'j',
  itemId: 'i',
  fileName,
  sizeBytes: 8000,
  status: 'QUEUED',
  step: null,
  attempts: 0,
  maxAttempts: MOCK_MAX_ATTEMPTS,
  error: null,
  chunkCount: null,
  createdAt: '',
  updatedAt: '',
})

function run(job: IngestionJob, ticks: number): string[] {
  const seen: string[] = []
  let current = job
  for (let i = 0; i < ticks; i++) {
    current = advance(current, 'now')
    seen.push(`${current.status}:${current.step ?? '-'}`)
  }
  return seen
}

describe('mock worker', () => {
  it('runs the six steps in order, then succeeds and stays done', () => {
    expect(run(queued('a.pdf'), 8)).toEqual([
      'RUNNING:FETCH',
      'RUNNING:PARSE',
      'RUNNING:SCREEN',
      'RUNNING:CHUNK',
      'RUNNING:EMBED',
      'RUNNING:INDEX',
      'SUCCEEDED:INDEX',
      'SUCCEEDED:INDEX',
    ])
  })

  it('retries a failing file, then moves it to the dead-letter queue', () => {
    expect(run(queued('fail.pdf'), 7)).toEqual([
      'RUNNING:FETCH',
      'FAILED:PARSE',
      'RUNNING:FETCH',
      'FAILED:PARSE',
      'RUNNING:FETCH',
      'DEAD_LETTER:PARSE',
      'DEAD_LETTER:PARSE',
    ])
  })
})
