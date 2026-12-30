import type { AuthProviderProps } from 'react-oidc-context'

import type { AppConfig } from '../config'
import { safeReturnTo } from './returnTo'

/** Moves the app to a path after sign-in; main.tsx passes the router's navigate. */
export type ReturnNavigator = (path: string) => void

const replaceAddress: ReturnNavigator = (path) => {
  window.history.replaceState({}, document.title, path)
}

/** Keycloak settings: authorization code flow with PKCE, public client. */
export function oidcSettings(
  config: AppConfig,
  origin: string,
  navigate: ReturnNavigator = replaceAddress,
): AuthProviderProps {
  return {
    authority: config.oidcAuthority,
    client_id: config.oidcClientId,
    redirect_uri: `${origin}/`,
    post_logout_redirect_uri: `${origin}/`,
    scope: 'openid profile email',
    automaticSilentRenew: true,
    // Back to the page the user started from (see returnTo.ts), which also removes
    // ?code=…&state=… from the address bar.
    onSigninCallback: (user) => {
      navigate(safeReturnTo(user?.state) ?? window.location.pathname)
    },
  }
}

/** Name shown in the header, from the ID token's standard claims. */
export function displayNameOf(profile: Record<string, unknown> | undefined): string {
  const name = profile?.name ?? profile?.preferred_username
  return typeof name === 'string' && name.length > 0 ? name : 'Signed in'
}
