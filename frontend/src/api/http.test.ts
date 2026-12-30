import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { z } from 'zod'

import { server } from '@/test/server'

import { ApiError, NETWORK_ERROR_STATUS } from './ApiError'
import { createHttpClient } from './http'

const itemSchema = z.object({ id: z.string() })
const client = createHttpClient('/api', () => 'token-123')

async function failureOf(promise: Promise<unknown>): Promise<ApiError> {
  const error: unknown = await promise.then(
    () => null,
    (e: unknown) => e,
  )
  if (!(error instanceof ApiError)) {
    throw new Error('Expected an ApiError')
  }
  return error
}

describe('createHttpClient', () => {
  it('sends the Bearer token and returns the parsed body', async () => {
    let authorization: string | null = null
    server.use(
      http.get('*/api/items/1', ({ request }) => {
        authorization = request.headers.get('Authorization')
        return HttpResponse.json({ id: '1' })
      }),
    )

    await expect(client.get('/items/1', itemSchema)).resolves.toEqual({ id: '1' })
    expect(authorization).toBe('Bearer token-123')
  })

  it('sends no Authorization header when signed out', async () => {
    let hasAuthorization = true
    server.use(
      http.get('*/api/items/1', ({ request }) => {
        hasAuthorization = request.headers.has('Authorization')
        return HttpResponse.json({ id: '1' })
      }),
    )

    await createHttpClient('/api', () => undefined).get('/items/1', itemSchema)
    expect(hasAuthorization).toBe(false)
  })

  it('posts and puts JSON bodies', async () => {
    const received: unknown[] = []
    server.use(
      http.post('*/api/items', async ({ request }) => {
        received.push(request.headers.get('Content-Type'), await request.json())
        return HttpResponse.json({ id: 'new' }, { status: 201 })
      }),
      http.put('*/api/items/1', async ({ request }) => {
        received.push(await request.json())
        return HttpResponse.json({ id: '1' })
      }),
    )

    await client.post('/items', { title: 'Leave policy' }, itemSchema)
    await client.put('/items/1', { title: 'v2' }, itemSchema)
    expect(received).toEqual(['application/json', { title: 'Leave policy' }, { title: 'v2' }])
  })

  it('uploads multipart form data and accepts 202', async () => {
    let contentType: string | null = null
    server.use(
      http.post('*/api/items/1/files', ({ request }) => {
        contentType = request.headers.get('Content-Type')
        return HttpResponse.json({ jobId: 'job-1' }, { status: 202 })
      }),
    )
    // A text field: jsdom Blobs cannot pass through MSW's fetch interception.
    // File uploads are covered in Step 13.
    const form = new FormData()
    form.append('note', 'hello')

    await expect(
      client.upload('/items/1/files', form, z.object({ jobId: z.string() })),
    ).resolves.toEqual({ jobId: 'job-1' })
    expect(contentType).toMatch(/^multipart\/form-data; boundary=/)
  })

  it('accepts 204 with no body', async () => {
    server.use(http.post('*/api/items/1/submit', () => new HttpResponse(null, { status: 204 })))
    await expect(client.post('/items/1/submit', {}, z.undefined())).resolves.toBeUndefined()
  })

  it.each([401, 403, 404, 409, 422, 503])('maps a %i error body to ApiError', async (status) => {
    server.use(
      http.get('*/api/items/1', () =>
        HttpResponse.json(
          {
            code: `CODE_${status}`,
            message: 'Plain words',
            requestId: 'req-42',
            details: [{ field: 'title', reason: 'is required' }],
          },
          { status },
        ),
      ),
    )

    const error = await failureOf(client.get('/items/1', itemSchema))
    expect(error).toMatchObject({
      status,
      code: `CODE_${status}`,
      message: 'Plain words',
      requestId: 'req-42',
      details: [{ field: 'title', reason: 'is required' }],
    })
  })

  it('handles an error body that is not JSON', async () => {
    server.use(
      http.get(
        '*/api/items/1',
        () => new HttpResponse('<html>Bad gateway</html>', { status: 502 }),
      ),
    )

    const error = await failureOf(client.get('/items/1', itemSchema))
    expect(error).toMatchObject({ status: 502, code: 'HTTP_502', details: [] })
    expect(error.message).not.toBe('')
  })

  it('reports a network failure with status 0', async () => {
    server.use(http.get('*/api/items/1', () => HttpResponse.error()))

    const error = await failureOf(client.get('/items/1', itemSchema))
    expect(error.status).toBe(NETWORK_ERROR_STATUS)
    expect(error.code).toBe('NETWORK_ERROR')
  })

  it('rejects a response that does not match the schema', async () => {
    server.use(http.get('*/api/items/1', () => HttpResponse.json({ unexpected: true })))

    const error = await failureOf(client.get('/items/1', itemSchema))
    expect(error.code).toBe('INVALID_RESPONSE')
  })
})

describe('ApiError.isClientError', () => {
  it.each([
    [400, true],
    [499, true],
    [500, false],
    [0, false],
  ])('status %i → %s', (status, expected) => {
    expect(new ApiError(status, { code: 'X', message: 'x' }).isClientError).toBe(expected)
  })
})
