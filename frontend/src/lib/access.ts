/** Classification levels, lowest to highest (spec D2 §4); also a user's clearance. */
export const CLASSIFICATIONS = ['INTERNAL', 'CONFIDENTIAL', 'RESTRICTED'] as const
export type Classification = (typeof CLASSIFICATIONS)[number]

/** Who an item is meant for, before the clearance check (backend `Visibility`). */
export const VISIBILITIES = ['ORGANIZATION', 'DEPARTMENT', 'GROUPS'] as const
export type Visibility = (typeof VISIBILITIES)[number]

export const VISIBILITY_LABELS: Readonly<Record<Visibility, string>> = {
  ORGANIZATION: 'Everyone signed in',
  DEPARTMENT: 'My department only',
  GROUPS: 'My department and chosen groups',
}

/** Realm roles from the dev Keycloak realm. */
export const ROLES = { reader: 'reader', author: 'author', reviewer: 'reviewer', admin: 'admin' }
