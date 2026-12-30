import type { z } from 'zod'

import { ApiError } from './ApiError'

/** Returns the current access token, or undefined when signed out. */
export type TokenSource = () => string | undefined

export interface HttpClient {
  get<T>(path: string, schema: z.ZodType<T>): Promise<T>
  post<T>(path: string, body: unknown, schema: z.ZodType<T>): Promise<T>
  put<T>(path: string, body: unknown, schema: z.ZodType<T>): Promise<T>
  upload<T>(path: string, form: FormData, schema: z.ZodType<T>): Promise<T>
}

interface RequestOptions<T> {
  method: 'GET' | 'POST' | 'PUT'
  path: string
  schema: z.ZodType<T>
  body?: BodyInit
  contentType?: string
}

/**
 * Small fetch wrapper: adds the Bearer token, turns every failure into an ApiError,
 * and checks each response against a Zod schema so contract drift shows up at once.
 */
export function createHttpClient(baseUrl: string, getToken: TokenSource): HttpClient {
  async function request<T>(options: RequestOptions<T>): Promise<T> {
    const headers = new Headers({ Accept: 'application/json' })
    const token = getToken()
    if (token) {
      headers.set('Authorization', `Bearer ${token}`)
    }
    if (options.contentType) {
      headers.set('Content-Type', options.contentType)
    }

    const url = new URL(baseUrl + options.path, window.location.origin)
    const init: RequestInit = { method: options.method, headers }
    if (options.body !== undefined) {
      init.body = options.body
    }

    let response: Response
    try {
      response = await fetch(url, init)
    } catch (cause) {
      throw ApiError.network(cause)
    }

    if (!response.ok) {
      throw await ApiError.fromResponse(response)
    }

    const data: unknown = response.status === 204 ? undefined : await response.json()
    const parsed = options.schema.safeParse(data)
    if (!parsed.success) {
      throw new ApiError(response.status, {
        code: 'INVALID_RESPONSE',
        message: 'The server sent an unexpected response.',
      })
    }
    return parsed.data
  }

  return {
    get: (path, schema) => request({ method: 'GET', path, schema }),
    post: (path, body, schema) =>
      request({
        method: 'POST',
        path,
        schema,
        body: JSON.stringify(body),
        contentType: 'application/json',
      }),
    put: (path, body, schema) =>
      request({
        method: 'PUT',
        path,
        schema,
        body: JSON.stringify(body),
        contentType: 'application/json',
      }),
    // The browser sets the multipart boundary itself, so no Content-Type here.
    upload: (path, form, schema) => request({ method: 'POST', path, schema, body: form }),
  }
}
