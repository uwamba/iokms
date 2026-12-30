import type { AuthContextProps } from 'react-oidc-context'

/**
 * Sign-in keeps the page the user was on: the path travels in the OIDC `state`, which
 * oidc-client-ts stores in the browser and hands back after the redirect.
 */

interface ReturnState {
  readonly returnTo: string
}

/** The current page as a path: "/items/new?x=1#top". */
export function currentPath(): string {
  const { pathname, search, hash } = window.location
  return `${pathname}${search}${hash}`
}

/**
 * The page to go back to, or undefined. Only a path inside this app is accepted, never an
 * absolute or protocol-relative URL, so the state cannot become an open redirect.
 */
export function safeReturnTo(state: unknown): string | undefined {
  if (typeof state !== 'object' || state === null || !('returnTo' in state)) return undefined
  const { returnTo } = state as ReturnState
  if (typeof returnTo !== 'string') return undefined
  const isAppPath =
    returnTo.startsWith('/') && !returnTo.startsWith('//') && !returnTo.includes('\\')
  return isAppPath ? returnTo : undefined
}

/** Sends the user to Keycloak and brings them back to the page they are on now. */
export function signInHere(auth: Pick<AuthContextProps, 'signinRedirect'>): Promise<void> {
  const state: ReturnState = { returnTo: currentPath() }
  return auth.signinRedirect({ state })
}
