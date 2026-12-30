import type { FieldError } from '@/api/ApiError'

import type { FieldDefinition, FieldType } from '../types/api'

/**
 * The rules of the backend's FieldDefinition and KnowledgeType (taxonomy/domain), with the
 * 422 field paths and words of docs/api-contract.md, so the type editor shows the same
 * problems the server would answer with.
 */

/** FieldDefinition's key pattern. */
export const KEY_PATTERN = /^[a-z][a-z0-9_]*$/
export const MAX_KEY_LENGTH = 60

export interface FieldDraft {
  readonly key: string
  readonly label: string
  readonly type: FieldType
  readonly required: boolean
  readonly choices: readonly string[]
  /** Saved before: its key may hold values in items, so it cannot change. */
  readonly locked: boolean
}

export interface TypeDraft {
  readonly name: string
  /** As typed; checked to be a whole number of at least 1. */
  readonly reviewCycleDays: string
  readonly fields: readonly FieldDraft[]
}

/** "Recovery time (hours)" → "recovery_time_hours"; accents dropped; starts with a letter. */
export function keyFromLabel(label: string): string {
  const key = label
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, MAX_KEY_LENGTH)
    .replace(/_+$/, '')
  if (key === '') return ''
  return /^[a-z]/.test(key) ? key : `f_${key}`.slice(0, MAX_KEY_LENGTH)
}

const blank = (value: string) => value.trim() === ''

/** Every problem, in form order: name, review cycle, then each field top to bottom. */
export function typeErrors(draft: TypeDraft): FieldError[] {
  const errors: FieldError[] = []
  if (blank(draft.name)) errors.push({ field: 'name', reason: 'is required' })

  const days = Number(draft.reviewCycleDays)
  if (!/^\s*\d+\s*$/.test(draft.reviewCycleDays) || !Number.isInteger(days) || days < 1) {
    errors.push({ field: 'reviewCycleDays', reason: 'must be at least 1 day' })
  }

  const seen = new Set<string>()
  draft.fields.forEach((field, index) => {
    const at = (part: string) => `fields[${index}].${part}`
    if (blank(field.label)) errors.push({ field: at('label'), reason: 'is required' })

    // An empty key under an empty label comes from the label: report the label only.
    const keyFollowsMissingLabel = field.key === '' && blank(field.label)
    if (keyFollowsMissingLabel) {
      // nothing more to say about this key
    } else if (!KEY_PATTERN.test(field.key) || field.key.length > MAX_KEY_LENGTH) {
      errors.push({ field: at('key'), reason: 'must be snake_case, e.g. recovery_time_hours' })
    } else if (seen.has(field.key)) {
      errors.push({ field: at('key'), reason: 'is used by another field' })
    }
    seen.add(field.key)

    const choices = field.choices.map((choice) => choice.trim())
    if (field.type === 'CHOICE') {
      if (choices.length === 0) {
        errors.push({ field: at('choices'), reason: 'needs at least one choice' })
      } else if (choices.some(blank) || new Set(choices).size !== choices.length) {
        errors.push({ field: at('choices'), reason: 'must not repeat or be blank' })
      }
    } else if (choices.length > 0) {
      errors.push({ field: at('choices'), reason: 'may only be set for a choice field' })
    }
  })
  return errors
}

/** The body of POST /departments/{id}/types and PUT /types/{id}. */
export function toTypeInput(draft: TypeDraft): {
  name: string
  reviewCycleDays: number
  fields: FieldDefinition[]
} {
  return {
    name: draft.name.trim(),
    reviewCycleDays: Number(draft.reviewCycleDays),
    fields: draft.fields.map((field) => ({
      key: field.key,
      label: field.label.trim(),
      type: field.type,
      required: field.required,
      choices: field.type === 'CHOICE' ? field.choices.map((choice) => choice.trim()) : [],
    })),
  }
}

/** A stored type, ready to edit: its fields' keys are locked. */
export function draftFromType(type: {
  name: string
  reviewCycleDays: number
  fields: readonly FieldDefinition[]
}): TypeDraft {
  return {
    name: type.name,
    reviewCycleDays: String(type.reviewCycleDays),
    fields: type.fields.map((field) => ({ ...field, locked: true })),
  }
}

export const FIELD_TYPE_LABELS: Readonly<Record<FieldType, string>> = {
  TEXT: 'Text',
  NUMBER: 'Number',
  DATE: 'Date',
  CHOICE: 'Choice',
  PERSON: 'Person',
  LINK: 'Link',
  FILE: 'File',
}
