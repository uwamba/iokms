import { describe, expect, it } from 'vitest'

import type { Viewer } from '@/app/auth/viewer'

import { ITEM_STATUSES, type ItemStatus } from './api'
import { availableActions, type ItemAction } from './lifecycle'

const author: Viewer = { userId: 'u-owner', roles: ['reader', 'author'] }
const otherAuthor: Viewer = { userId: 'u-other', roles: ['reader', 'author'] }
const reviewer: Viewer = { userId: 'u-rev', roles: ['reader', 'reviewer'] }
const reader: Viewer = { userId: 'u-read', roles: ['reader'] }

const item = (status: ItemStatus) => ({ status, ownerId: 'u-owner' })

describe('availableActions', () => {
  // Every cell: status × viewer → actions shown.
  const table: [ItemStatus, Viewer, ItemAction[]][] = [
    ['DRAFT', author, ['edit', 'submit']],
    ['DRAFT', otherAuthor, []],
    ['DRAFT', reviewer, []],
    ['DRAFT', reader, []],
    ['IN_REVIEW', author, []],
    ['IN_REVIEW', reviewer, ['approve', 'reject']],
    ['IN_REVIEW', reader, []],
    ['PUBLISHED', author, ['edit']],
    ['PUBLISHED', otherAuthor, ['edit']],
    ['PUBLISHED', reviewer, []],
    ['DUE_FOR_REVIEW', author, []],
    ['DUE_FOR_REVIEW', reviewer, []],
    ['ARCHIVED', author, []],
    ['ARCHIVED', reviewer, []],
  ]

  it.each(table)('%s for %o → %o', (status, viewer, expected) => {
    expect(availableActions(item(status), viewer)).toEqual(expected)
  })

  it('covers every status', () => {
    expect(new Set(table.map(([status]) => status))).toEqual(new Set(ITEM_STATUSES))
  })
})
