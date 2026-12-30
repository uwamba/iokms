import { useMemo } from 'react'
import { useAuth } from 'react-oidc-context'
import { z } from 'zod'

/** The signed-in user as the UI sees it: used only to show or hide controls. */
export interface Viewer {
  readonly userId: string
  readonly roles: readonly string[]
}

const claimsSchema = z.object({
  sub: z.string().default(''),
  realm_access: z.object({ roles: z.array(z.string()) }).optional(),
})

/**
 * Reads the subject and realm roles from the access token's payload. The signature is not
 * checked here: the backend checks it on every call and makes every real decision.
 */
export function viewerFromToken(token: string | undefined): Viewer {
  const payload = token?.split('.')[1]
  if (!payload) {
    return { userId: '', roles: [] }
  }
  try {
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const json: unknown = JSON.parse(atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, '=')))
    const claims = claimsSchema.parse(json)
    return { userId: claims.sub, roles: claims.realm_access?.roles ?? [] }
  } catch {
    return { userId: '', roles: [] }
  }
}

export function useViewer(): Viewer {
  const token = useAuth().user?.access_token
  return useMemo(() => viewerFromToken(token), [token])
}

export function hasRole(viewer: Viewer, role: string): boolean {
  return viewer.roles.includes(role)
}
