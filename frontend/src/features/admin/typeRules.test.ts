import { describe, expect, it } from 'vitest'

import { FIELD_TYPES } from '../types/api'
import {
  draftFromType,
  keyFromLabel,
  toTypeInput,
  typeErrors,
  type FieldDraft,
  type TypeDraft,
} from './typeRules'

const field = (overrides: Partial<FieldDraft> = {}): FieldDraft => ({
  key: 'system',
  label: 'System',
  type: 'TEXT',
  required: false,
  choices: [],
  locked: false,
  ...overrides,
})
const draft = (fields: FieldDraft[], overrides: Partial<TypeDraft> = {}): TypeDraft => ({
  name: 'Disaster recovery',
  reviewCycleDays: '180',
  fields,
  ...overrides,
})

describe('keyFromLabel', () => {
  it.each([
    ['Recovery time (hours)', 'recovery_time_hours'],
    ['  Last test date ', 'last_test_date'],
    ['Système', 'systeme'],
    ['Owner / Team', 'owner_team'],
    ['2nd approver', 'f_2nd_approver'],
    ['!!!', ''],
  ])('%j → %j', (label, key) => {
    expect(keyFromLabel(label)).toBe(key)
  })

  it('always gives a key the backend accepts, or nothing', () => {
    for (const label of ['A', 'Ünïcödé label', '__x__', '9', 'very '.repeat(30)]) {
      const key = keyFromLabel(label)
      expect(key === '' || /^[a-z][a-z0-9_]*$/.test(key)).toBe(true)
      expect(key.length).toBeLessThanOrEqual(60)
    }
  })
})

describe('typeErrors (mirrors FieldDefinitionTest and KnowledgeTypeTest)', () => {
  it('accepts a valid type, and a type without fields', () => {
    expect(
      typeErrors(draft([field(), field({ key: 'recovery_time_hours', label: 'Hours' })])),
    ).toEqual([])
    expect(typeErrors(draft([], { name: 'Note', reviewCycleDays: '365' }))).toEqual([])
  })

  it.each(['system', 'a1', 'last_test_date'])('accepts the key %j', (key) => {
    expect(typeErrors(draft([field({ key })]))).toEqual([])
  })

  it.each(['System', '1system', '_system', 'has space', 'with-dash', ''])(
    'refuses the key %j',
    (key) => {
      expect(typeErrors(draft([field({ key })]))).toEqual([
        { field: 'fields[0].key', reason: 'must be snake_case, e.g. recovery_time_hours' },
      ])
    },
  )

  it('needs a name, a positive whole review cycle and a label', () => {
    expect(
      typeErrors(draft([field({ label: '   ' })], { name: ' ', reviewCycleDays: '0' })),
    ).toEqual([
      { field: 'name', reason: 'is required' },
      { field: 'reviewCycleDays', reason: 'must be at least 1 day' },
      { field: 'fields[0].label', reason: 'is required' },
    ])
    for (const days of ['-3', '2.5', 'ten', '']) {
      expect(typeErrors(draft([], { reviewCycleDays: days }))).toEqual([
        { field: 'reviewCycleDays', reason: 'must be at least 1 day' },
      ])
    }
  })

  it('reports only the label when both label and key are still empty', () => {
    expect(typeErrors(draft([field({ label: '', key: '' })]))).toEqual([
      { field: 'fields[0].label', reason: 'is required' },
    ])
  })

  it('refuses a duplicate key on the later field', () => {
    expect(typeErrors(draft([field(), field({ label: 'Other' })]))).toEqual([
      { field: 'fields[1].key', reason: 'is used by another field' },
    ])
  })

  it('needs choices for a choice field, distinct and not blank', () => {
    const choice = (choices: string[]) => draft([field({ type: 'CHOICE', choices })])
    expect(typeErrors(choice([]))).toEqual([
      { field: 'fields[0].choices', reason: 'needs at least one choice' },
    ])
    expect(typeErrors(choice(['Low', 'Low ']))).toEqual([
      { field: 'fields[0].choices', reason: 'must not repeat or be blank' },
    ])
    expect(typeErrors(choice(['Low', ' ']))).toHaveLength(1)
    expect(typeErrors(choice(['Low', 'High']))).toEqual([])
  })

  it.each(FIELD_TYPES.filter((type) => type !== 'CHOICE'))(
    'refuses choices on a %s field',
    (type) => {
      expect(typeErrors(draft([field({ type, choices: ['A'] })]))).toEqual([
        { field: 'fields[0].choices', reason: 'may only be set for a choice field' },
      ])
    },
  )
})

describe('toTypeInput / draftFromType', () => {
  it('trims, converts the cycle and keeps choices only for choice fields', () => {
    expect(
      toTypeInput(
        draft(
          [
            field({ label: '  Recovery time  ' }),
            field({ key: 'impact', type: 'CHOICE', choices: [' Low', 'High '] }),
          ],
          {
            name: '  Disaster recovery ',
          },
        ),
      ),
    ).toEqual({
      name: 'Disaster recovery',
      reviewCycleDays: 180,
      fields: [
        { key: 'system', label: 'Recovery time', type: 'TEXT', required: false, choices: [] },
        {
          key: 'impact',
          label: 'System',
          type: 'CHOICE',
          required: false,
          choices: ['Low', 'High'],
        },
      ],
    })
  })

  it('locks the keys of a stored type, which items may already use', () => {
    const stored = {
      name: 'Policy',
      reviewCycleDays: 365,
      fields: [
        { key: 'audience', label: 'Audience', type: 'TEXT' as const, required: true, choices: [] },
      ],
    }
    expect(draftFromType(stored)).toEqual({
      name: 'Policy',
      reviewCycleDays: '365',
      fields: [{ ...stored.fields[0], locked: true }],
    })
  })
})
