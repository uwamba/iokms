import type { FieldError } from '@/api/ApiError'

import type { FieldDefinition, FieldType, KnowledgeType } from './api'

/**
 * The same checks and the same words as the backend's FieldValuesValidator and its rules
 * (taxonomy/domain), so the editor shows the error the server would answer with 422.
 * The server still checks everything; this only saves a round trip.
 */

export const TEXT_MAX_LENGTH = 5000
export const REFERENCE_MAX_LENGTH = 200

type Rule = (field: FieldDefinition, value: string) => string | undefined

// java.math.BigDecimal(String): optional sign, digits with an optional point, optional exponent.
const DECIMAL = /^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?$/
const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/
// Java's \S: anything but space, \t, \n, \x0B, \f, \r.
const NO_SPACES = /^[^ \t\n\v\f\r]+$/
const ANY_SPACE = /\s/

function isRealDate(value: string): boolean {
  const match = ISO_DATE.exec(value)
  if (!match) return false
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])]
  if (month < 1 || month > 12 || day < 1) return false
  const leap = (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0
  const daysInMonth = [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
  return day <= (daysInMonth[month - 1] ?? 0)
}

function isHttpLink(value: string): boolean {
  // java.net.URI refuses spaces anywhere; the WHATWG URL parser would encode them.
  if (ANY_SPACE.test(value)) return false
  try {
    const url = new URL(value)
    return (url.protocol === 'http:' || url.protocol === 'https:') && url.hostname !== ''
  } catch {
    return false
  }
}

const reference: Rule = (_field, value) =>
  value.length <= REFERENCE_MAX_LENGTH && NO_SPACES.test(value)
    ? undefined
    : `must be an id without spaces, at most ${REFERENCE_MAX_LENGTH} characters`

const RULES: Readonly<Record<FieldType, Rule>> = {
  TEXT: (_field, value) =>
    value.length > TEXT_MAX_LENGTH ? `must be at most ${TEXT_MAX_LENGTH} characters` : undefined,
  NUMBER: (_field, value) => (DECIMAL.test(value.trim()) ? undefined : 'must be a number'),
  DATE: (_field, value) =>
    isRealDate(value.trim()) ? undefined : 'must be a date like 2026-11-12',
  CHOICE: (field, value) =>
    field.choices.includes(value) ? undefined : `must be one of: ${field.choices.join(', ')}`,
  PERSON: reference,
  LINK: (_field, value) => (isHttpLink(value.trim()) ? undefined : 'must be an http or https link'),
  FILE: reference,
}

const isBlank = (value: string | undefined): value is undefined =>
  value === undefined || value.trim() === ''

/** One field's problem, or undefined when the value is acceptable. */
export function fieldViolation(
  field: FieldDefinition,
  value: string | undefined,
): string | undefined {
  if (isBlank(value)) {
    return field.required ? 'is required' : undefined
  }
  return RULES[field.type](field, value)
}

/** Every problem: defined fields in display order, then unknown keys sorted (as the backend). */
export function fieldErrors(type: KnowledgeType, values: Record<string, string>): FieldError[] {
  const errors: FieldError[] = []
  for (const field of type.fields) {
    const reason = fieldViolation(field, values[field.key])
    if (reason) errors.push({ field: field.key, reason })
  }
  const known = new Set(type.fields.map((field) => field.key))
  Object.keys(values)
    .filter((key) => !known.has(key))
    .sort()
    .forEach((key) => errors.push({ field: key, reason: `is not a field of ${type.name}` }))
  return errors
}

/** Only the given values, as the backend stores them (blank values are left out). */
export function givenValues(values: Record<string, string>): Record<string, string> {
  return Object.fromEntries(Object.entries(values).filter(([, value]) => !isBlank(value)))
}
