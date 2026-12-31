import { ApiError } from '@/api/ApiError'

/**
 * A 404 from an admin list endpoint means the server does not offer the feature yet (the
 * backend builds these after the web app; see docs/api-contract.md, "Endpoint index"), not
 * that something is broken. Items use 404 for "missing or hidden", so this is admin-only.
 */
export function isMissingEndpoint(error: unknown): boolean {
  return error instanceof ApiError && error.status === 404
}

export function requestIdOf(error: unknown): string | undefined {
  return error instanceof ApiError ? error.requestId : undefined
}
