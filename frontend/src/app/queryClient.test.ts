import { describe, expect, it } from 'vitest'

import { ApiError } from '@/api/ApiError'

import { createQueryClient, shouldRetry } from './queryClient'

const error = (status: number) => new ApiError(status, { code: 'X', message: 'x' })

describe('shouldRetry', () => {
  it('never retries a 4xx answer', () => {
    expect(shouldRetry(0, error(404))).toBe(false)
  })

  it('retries server and network errors twice', () => {
    expect(shouldRetry(0, error(503))).toBe(true)
    expect(shouldRetry(1, error(0))).toBe(true)
    expect(shouldRetry(2, error(503))).toBe(false)
  })

  it('is the default for queries', () => {
    expect(createQueryClient().getDefaultOptions().queries?.retry).toBe(shouldRetry)
  })
})
