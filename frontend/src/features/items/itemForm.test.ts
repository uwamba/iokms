import { describe, expect, it } from 'vitest'

import type { KnowledgeType } from '@/features/types/api'
import { SEED_TYPES } from '@/mocks/db'

import type { ItemDetail } from './api'
import {
  formPathOf,
  itemFormSchema,
  newItemValues,
  parseGroups,
  toItemInput,
  valuesFromItem,
  type ItemFormValues,
} from './itemForm'

const [policyType, drType] = SEED_TYPES as [(typeof SEED_TYPES)[0], (typeof SEED_TYPES)[0]]

const issuesOf = (values: ItemFormValues, type: KnowledgeType | undefined = drType) => {
  const result = itemFormSchema(type).safeParse(values)
  return result.success
    ? {}
    : Object.fromEntries(result.error.issues.map((issue) => [issue.path.join('.'), issue.message]))
}

const validDr: ItemFormValues = {
  ...newItemValues(),
  typeId: drType.id,
  title: 'Mail server',
  fields: { recovery_time_hours: '4', severity: 'High', runbook_link: '' },
}

describe('itemFormSchema', () => {
  it('accepts a valid item', () => {
    expect(issuesOf(validDr)).toEqual({})
  })

  it('needs a type, a title and the required fields, using the backend words', () => {
    expect(
      itemFormSchema(undefined)
        .safeParse(newItemValues())
        .error?.issues.map((i) => [i.path.join('.'), i.message]),
    ).toEqual([
      ['typeId', 'is required'],
      ['title', 'is required'],
    ])
    expect(issuesOf({ ...validDr, title: '  ', fields: {} })).toEqual({
      title: 'is required',
      'fields.recovery_time_hours': 'is required',
      'fields.severity': 'is required',
    })
  })

  it('applies the field rules of the chosen type', () => {
    expect(
      issuesOf({ ...validDr, fields: { ...validDr.fields, recovery_time_hours: 'four' } }),
    ).toEqual({ 'fields.recovery_time_hours': 'must be a number' })
  })

  it('needs a group for GROUPS visibility only', () => {
    expect(issuesOf({ ...validDr, visibility: 'GROUPS', allowedGroups: ' , ' })).toEqual({
      allowedGroups: 'needs at least one group',
    })
    expect(issuesOf({ ...validDr, visibility: 'GROUPS', allowedGroups: 'managers' })).toEqual({})
  })
})

describe('toItemInput', () => {
  it('trims the title, drops blank fields and keeps groups only for GROUPS', () => {
    expect(toItemInput({ ...validDr, title: '  Mail server ', allowedGroups: 'managers' })).toEqual(
      {
        title: 'Mail server',
        content: '',
        fieldValues: { recovery_time_hours: '4', severity: 'High' },
        policy: { visibility: 'DEPARTMENT', classification: 'INTERNAL', allowedGroups: [] },
      },
    )
    expect(
      toItemInput({ ...validDr, visibility: 'GROUPS', allowedGroups: 'a, b,a' }).policy
        .allowedGroups,
    ).toEqual(['a', 'b'])
  })
})

describe('valuesFromItem', () => {
  const base: ItemDetail = {
    id: 'i',
    title: 'Leave',
    typeId: policyType.id,
    typeName: 'Policy',
    status: 'DRAFT',
    ownerId: 'u',
    ownerName: 'U',
    updatedAt: '',
    revision: 1,
    policy: { visibility: 'GROUPS', classification: 'CONFIDENTIAL', allowedGroups: ['a', 'b'] },
    published: { number: 1, content: 'old', fieldValues: { audience: 'All staff' } },
    draft: { number: 2, content: 'new', fieldValues: { audience: 'Managers' } },
  }

  it('starts from the draft, with every field of the type present', () => {
    expect(valuesFromItem(base, policyType)).toMatchObject({
      content: 'new',
      fields: { effective_date: '', audience: 'Managers', policy_owner: '' },
      visibility: 'GROUPS',
      classification: 'CONFIDENTIAL',
      allowedGroups: 'a, b',
    })
  })

  it('starts from the published version when there is no draft', () => {
    expect(valuesFromItem({ ...base, draft: null }, policyType).content).toBe('old')
  })
})

describe('formPathOf / parseGroups', () => {
  it('places server errors on the title or a type field, or nowhere', () => {
    expect(formPathOf({ field: 'title', reason: 'x' }, drType)).toBe('title')
    expect(formPathOf({ field: 'severity', reason: 'x' }, drType)).toBe('fields.severity')
    expect(formPathOf({ field: 'legacy', reason: 'x' }, drType)).toBeUndefined()
  })

  it('splits, trims and de-duplicates groups', () => {
    expect(parseGroups(' a ,b,, a')).toEqual(['a', 'b'])
  })
})
