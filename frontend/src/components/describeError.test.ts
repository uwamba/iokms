import { describe, expect, it } from 'vitest'

import { ApiError } from '@/api/ApiError'

import { describeError } from './describeError'

const apiError = (status: number) =>
  new ApiError(status, { code: 'C', message: 'Server says no.', requestId: 'req-1' })

describe('describeError', () => {
  it('asks to sign in again on 401', () => {
    expect(describeError(apiError(401))).toMatchObject({
      title: 'Your session has ended',
      action: 'signin',
      requestId: 'req-1',
    })
  })

  it.each([
    [403, 'Not allowed'],
    [404, 'Not found'],
    [409, 'This action is not possible now'],
    [422, 'Some fields need attention'],
  ])('shows the server message for %i without retry', (status, title) => {
    expect(describeError(apiError(status))).toEqual({
      title,
      message: 'Server says no.',
      requestId: 'req-1',
      action: 'none',
    })
  })

  it.each([503, 0])('offers a retry when the service is unavailable (%i)', (status) => {
    const description = describeError(apiError(status))
    expect(description.title).toBe('Service unavailable')
    expect(description.message).toMatch(/try again/)
    expect(description.action).toBe('retry')
  })

  it('offers a retry for other server errors', () => {
    expect(describeError(apiError(500))).toMatchObject({
      title: 'Something went wrong',
      action: 'retry',
    })
  })

  it('handles errors that are not ApiError', () => {
    expect(describeError(new Error('boom'))).toMatchObject({ message: 'boom', action: 'retry' })
    expect(describeError('odd').message).toBe('An unexpected error occurred.')
  })
})
