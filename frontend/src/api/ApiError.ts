import { z } from 'zod'

/** One field that failed its type's rules (422); the backend's FieldError(field, reason). */
export const fieldErrorSchema = z.object({
  field: z.string(),
  reason: z.string(),
})

/** The single error body every API failure uses (spec D6 §3). */
export const apiErrorBodySchema = z.object({
  code: z.string(),
  message: z.string(),
  requestId: z.string().optional(),
  details: z.array(fieldErrorSchema).optional(),
})

export type FieldError = z.infer<typeof fieldErrorSchema>
export type ApiErrorBody = z.infer<typeof apiErrorBodySchema>

/** Status 0 means the request never got an HTTP answer. */
export const NETWORK_ERROR_STATUS = 0

export class ApiError extends Error {
  override readonly name = 'ApiError'
  readonly status: number
  readonly code: string
  readonly requestId: string | undefined
  readonly details: readonly FieldError[]

  constructor(status: number, body: ApiErrorBody) {
    super(body.message)
    this.status = status
    this.code = body.code
    this.requestId = body.requestId
    this.details = body.details ?? []
  }

  /** Builds an error from a failed response, even when its body is not the standard format. */
  static async fromResponse(response: Response): Promise<ApiError> {
    const body: unknown = await response.json().catch(() => null)
    const parsed = apiErrorBodySchema.safeParse(body)
    if (parsed.success) {
      return new ApiError(response.status, parsed.data)
    }
    return new ApiError(response.status, {
      code: `HTTP_${response.status}`,
      message: response.statusText || `Request failed with status ${response.status}`,
    })
  }

  static network(cause: unknown): ApiError {
    const error = new ApiError(NETWORK_ERROR_STATUS, {
      code: 'NETWORK_ERROR',
      message: 'The server could not be reached.',
    })
    error.cause = cause
    return error
  }

  /** Client errors (4xx) will fail the same way again, so they are not retried. */
  get isClientError(): boolean {
    return this.status >= 400 && this.status < 500
  }
}
