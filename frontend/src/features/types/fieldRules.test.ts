import { describe, expect, it } from 'vitest'

import type { FieldDefinition, FieldType, KnowledgeType } from './api'
import { fieldErrors, fieldViolation, givenValues } from './fieldRules'

// Same type and values as the backend's FieldValuesValidatorTest, so both sides agree.
const field = (key: string, type: FieldType, required = false, choices: string[] = []) =>
  ({ key, label: key, type, required, choices }) satisfies FieldDefinition

const incident: KnowledgeType = {
  id: 't-1',
  departmentId: 'd-1',
  name: 'Incident',
  reviewCycleDays: 90,
  fields: [
    field('summary', 'TEXT', true),
    field('hours', 'NUMBER'),
    field('occurred', 'DATE'),
    field('impact', 'CHOICE', false, ['Low', 'High']),
    field('reporter', 'PERSON'),
    field('link', 'LINK'),
    field('evidence', 'FILE'),
  ],
}

describe('fieldErrors (mirrors backend FieldValuesValidator)', () => {
  it('accepts valid values of every type', () => {
    expect(
      fieldErrors(incident, {
        summary: 'Mail server down',
        hours: '2.5',
        occurred: '2026-11-12',
        impact: 'High',
        reporter: 'jdoe',
        link: 'https://tickets.example.rw/42',
        evidence: 'files/42/log.txt',
      }),
    ).toEqual([])
  })

  it('reports every invalid value in display order, with the backend words', () => {
    expect(
      fieldErrors(incident, {
        summary: 'x'.repeat(5001),
        hours: 'two',
        occurred: 'yesterday',
        impact: 'Medium',
        reporter: 'John Doe',
        link: 'ftp://x',
        evidence: 'my file.txt',
      }),
    ).toEqual([
      { field: 'summary', reason: 'must be at most 5000 characters' },
      { field: 'hours', reason: 'must be a number' },
      { field: 'occurred', reason: 'must be a date like 2026-11-12' },
      { field: 'impact', reason: 'must be one of: Low, High' },
      {
        field: 'reporter',
        reason: 'must be an id without spaces, at most 200 characters',
      },
      { field: 'link', reason: 'must be an http or https link' },
      {
        field: 'evidence',
        reason: 'must be an id without spaces, at most 200 characters',
      },
    ])
  })

  it('treats missing and blank values as not given', () => {
    expect(fieldErrors(incident, {})).toEqual([{ field: 'summary', reason: 'is required' }])
    expect(fieldErrors(incident, { summary: '  ' })).toEqual([
      { field: 'summary', reason: 'is required' },
    ])
    expect(fieldErrors(incident, { summary: 'ok', hours: '' })).toEqual([])
  })

  it('lists unknown keys last, sorted', () => {
    expect(fieldErrors(incident, { zeta: '1', alpha: '2', hours: 'x' })).toEqual([
      { field: 'summary', reason: 'is required' },
      { field: 'hours', reason: 'must be a number' },
      { field: 'alpha', reason: 'is not a field of Incident' },
      { field: 'zeta', reason: 'is not a field of Incident' },
    ])
  })
})

describe('fieldViolation per type', () => {
  it.each(['4', '2.5', '-1', '+3', '.5', '5.', '1e5', '1E+5', ' 7 '])('NUMBER accepts %j', (v) => {
    expect(fieldViolation(field('n', 'NUMBER'), v)).toBeUndefined()
  })

  it.each(['two', '1,5', '1.2.3', 'e5', '0x10', '- 1'])('NUMBER refuses %j', (v) => {
    expect(fieldViolation(field('n', 'NUMBER'), v)).toBe('must be a number')
  })

  // The backend's DateRuleTest values.
  it.each(['2026-11-12', ' 2026-11-12 ', '2028-02-29', '2000-02-29'])('DATE accepts %j', (v) => {
    expect(fieldViolation(field('d', 'DATE'), v)).toBeUndefined()
  })

  it.each(['12 Nov 2026', '2026-13-01', '2027-02-29', '12/11/2026', '1900-02-29', '2026-04-31'])(
    'DATE refuses %j',
    (v) => {
      expect(fieldViolation(field('d', 'DATE'), v)).toBe('must be a date like 2026-11-12')
    },
  )

  it('CHOICE is exact and case-sensitive', () => {
    const impact = field('i', 'CHOICE', false, ['Low', 'High'])
    expect(fieldViolation(impact, 'High')).toBeUndefined()
    expect(fieldViolation(impact, 'high')).toBe('must be one of: Low, High')
  })

  it.each(['http://intranet.ulk.ac.rw', 'HTTPS://example.rw/a?b=1', ' https://x.rw '])(
    'LINK accepts %j',
    (v) => {
      expect(fieldViolation(field('l', 'LINK'), v)).toBeUndefined()
    },
  )

  it.each(['ftp://x', 'example.rw', 'https://', 'https://x.rw/a b', 'mailto:a@b.rw'])(
    'LINK refuses %j',
    (v) => {
      expect(fieldViolation(field('l', 'LINK'), v)).toBe('must be an http or https link')
    },
  )

  it('PERSON and FILE allow at most 200 characters without spaces', () => {
    expect(fieldViolation(field('p', 'PERSON'), 'a'.repeat(200))).toBeUndefined()
    expect(fieldViolation(field('p', 'PERSON'), 'a'.repeat(201))).toMatch(/at most 200/)
    expect(fieldViolation(field('f', 'FILE'), 'a\tb')).toMatch(/without spaces/)
  })
})

describe('givenValues', () => {
  it('leaves out blank values', () => {
    expect(givenValues({ a: 'x', b: '', c: '  ' })).toEqual({ a: 'x' })
  })
})
