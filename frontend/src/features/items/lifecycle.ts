import { hasRole, type Viewer } from '@/app/auth/viewer'
import { ROLES } from '@/lib/access'

import type { ItemStatus } from './api'

/** What the UI can offer; each maps to one endpoint of spec D6 §1. */
export type ItemAction = 'edit' | 'submit' | 'approve' | 'reject'

/**
 * The moves of the backend's state classes (knowledge/domain) that have an endpoint:
 *   DRAFT      → update (PUT), submit
 *   IN_REVIEW  → approve, reject (send back)
 *   PUBLISHED  → edit (PUT starts a new draft version)
 * DUE_FOR_REVIEW and ARCHIVED have no user action in the API yet.
 */
const MOVES: Readonly<Record<ItemStatus, readonly ItemAction[]>> = {
  DRAFT: ['edit', 'submit'],
  IN_REVIEW: ['approve', 'reject'],
  PUBLISHED: ['edit'],
  DUE_FOR_REVIEW: [],
  ARCHIVED: [],
}

const REQUIRED_ROLE: Readonly<Record<ItemAction, string>> = {
  edit: ROLES.author,
  submit: ROLES.author,
  approve: ROLES.reviewer,
  reject: ROLES.reviewer,
}

/** Actions to show; only a hint, because the backend decides (403/409). */
export function availableActions(
  item: { readonly status: ItemStatus; readonly ownerId: string },
  viewer: Viewer,
): ItemAction[] {
  return MOVES[item.status].filter((action) => {
    if (!hasRole(viewer, REQUIRED_ROLE[action])) return false
    // A draft is worked on by its owner only.
    if (item.status === 'DRAFT') return item.ownerId === viewer.userId
    return true
  })
}

export const STATUS_LABELS: Readonly<Record<ItemStatus, string>> = {
  DRAFT: 'Draft',
  IN_REVIEW: 'In review',
  PUBLISHED: 'Published',
  DUE_FOR_REVIEW: 'Due for review',
  ARCHIVED: 'Archived',
}
