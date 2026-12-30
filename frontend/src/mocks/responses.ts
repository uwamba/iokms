import { HttpResponse } from 'msw'

import type { ApiErrorBody } from '@/api/ApiError'

let requestCounter = 0

/** An error in the one format of spec D6 §3, with a request id like the real one. */
export function failure(status: number, body: Omit<ApiErrorBody, 'requestId'>) {
  requestCounter += 1
  return HttpResponse.json({ ...body, requestId: `mock-${requestCounter}` }, { status })
}

export const notFound = () =>
  failure(404, { code: 'NOT_FOUND', message: 'The item does not exist.' })
