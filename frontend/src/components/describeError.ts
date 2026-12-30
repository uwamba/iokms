import { ApiError, NETWORK_ERROR_STATUS } from '@/api/ApiError'

export type ErrorAction = 'signin' | 'retry' | 'none'

export interface ErrorDescription {
  readonly title: string
  readonly message: string
  readonly requestId: string | undefined
  readonly action: ErrorAction
}

const TITLES: Readonly<Record<number, string>> = {
  401: 'Your session has ended',
  403: 'Not allowed',
  404: 'Not found',
  409: 'This action is not possible now',
  422: 'Some fields need attention',
  503: 'Service unavailable',
}

/** Turns any thrown value into what the user should read and can do (spec D6 §3). */
export function describeError(error: unknown): ErrorDescription {
  if (!(error instanceof ApiError)) {
    return {
      title: 'Something went wrong',
      message: error instanceof Error ? error.message : 'An unexpected error occurred.',
      requestId: undefined,
      action: 'retry',
    }
  }

  if (error.status === 401) {
    return {
      title: TITLES[401] ?? '',
      message: 'Please sign in again to continue.',
      requestId: error.requestId,
      action: 'signin',
    }
  }

  if (error.status === NETWORK_ERROR_STATUS || error.status === 503) {
    return {
      title: TITLES[503] ?? '',
      message: `${error.message} Please try again in a moment.`,
      requestId: error.requestId,
      action: 'retry',
    }
  }

  return {
    title: TITLES[error.status] ?? 'Something went wrong',
    message: error.message,
    requestId: error.requestId,
    action: error.isClientError ? 'none' : 'retry',
  }
}
