import { useEffect, type ReactNode } from 'react'
import { hasAuthParams, useAuth } from 'react-oidc-context'

import { FullPageMessage } from '@/components/FullPageMessage'
import { Button } from '@/components/ui/button'

import { signInHere } from './returnTo'

/**
 * Every page is behind login (spec D6 §1). Signed-out users are sent to Keycloak;
 * the page only renders once a token is present.
 */
export function RequireAuth({ children }: { readonly children: ReactNode }) {
  const auth = useAuth()
  const mustSignIn =
    !auth.isAuthenticated &&
    !auth.isLoading &&
    !auth.activeNavigator &&
    !auth.error &&
    !hasAuthParams()

  useEffect(() => {
    if (mustSignIn) {
      void signInHere(auth)
    }
  }, [mustSignIn, auth])

  if (auth.error) {
    return (
      <FullPageMessage>
        <div role="alert" className="space-y-3 text-center">
          <p className="font-medium text-white">Sign-in failed</p>
          <p className="text-sm text-sidebar-foreground/70">{auth.error.message}</p>
          <Button onClick={() => void signInHere(auth)}>Try again</Button>
        </div>
      </FullPageMessage>
    )
  }

  if (!auth.isAuthenticated) {
    return (
      <FullPageMessage>
        <p
          role="status"
          className="flex items-center justify-center gap-2 text-sm text-sidebar-foreground/80"
        >
          <span
            aria-hidden="true"
            className="size-4 animate-spin rounded-full border-2 border-teal-300 border-t-transparent"
          />
          Signing in…
        </p>
      </FullPageMessage>
    )
  }

  return children
}
