import { z } from 'zod'

import type { FieldError } from '@/api/ApiError'
import { CLASSIFICATIONS, VISIBILITIES } from '@/lib/access'

import type { KnowledgeType } from '../types/api'
import { fieldErrors, givenValues } from '../types/fieldRules'
import type { ItemDetail, ItemInput } from './api'

/** What the editor holds; field values stay strings, as the backend stores them. */
export interface ItemFormValues {
  typeId: string
  title: string
  content: string
  fields: Record<string, string>
  visibility: (typeof VISIBILITIES)[number]
  classification: (typeof CLASSIFICATIONS)[number]
  /** Comma-separated directory group names; used only for GROUPS visibility. */
  allowedGroups: string
}

export const REQUIRED = 'is required'
export const GROUPS_REQUIRED = 'needs at least one group'

export function parseGroups(text: string): string[] {
  return [
    ...new Set(
      text
        .split(',')
        .map((group) => group.trim())
        .filter(Boolean),
    ),
  ]
}

/** The editor's checks: the backend's field rules for the chosen type, plus title and policy. */
export function itemFormSchema(type: KnowledgeType | undefined) {
  return z
    .object({
      typeId: z.string(),
      title: z.string(),
      content: z.string(),
      fields: z.record(z.string(), z.string()),
      visibility: z.enum(VISIBILITIES),
      classification: z.enum(CLASSIFICATIONS),
      allowedGroups: z.string(),
    })
    .superRefine((values, ctx) => {
      if (!values.typeId || !type) {
        ctx.addIssue({ code: 'custom', path: ['typeId'], message: REQUIRED })
      }
      if (!values.title.trim()) {
        ctx.addIssue({ code: 'custom', path: ['title'], message: REQUIRED })
      }
      if (values.visibility === 'GROUPS' && parseGroups(values.allowedGroups).length === 0) {
        ctx.addIssue({ code: 'custom', path: ['allowedGroups'], message: GROUPS_REQUIRED })
      }
      if (type) {
        for (const error of fieldErrors(type, values.fields)) {
          ctx.addIssue({ code: 'custom', path: ['fields', error.field], message: error.reason })
        }
      }
    })
}

export function emptyFields(type: KnowledgeType | undefined): Record<string, string> {
  return Object.fromEntries((type?.fields ?? []).map((field) => [field.key, '']))
}

export function newItemValues(): ItemFormValues {
  return {
    typeId: '',
    title: '',
    content: '',
    fields: {},
    visibility: 'DEPARTMENT',
    classification: 'INTERNAL',
    allowedGroups: '',
  }
}

/** Starts from the version being worked on, or the live one when editing a published item. */
export function valuesFromItem(item: ItemDetail, type: KnowledgeType | undefined): ItemFormValues {
  const version = item.draft ?? item.published
  return {
    typeId: item.typeId,
    title: item.title,
    content: version?.content ?? '',
    fields: { ...emptyFields(type), ...version?.fieldValues },
    visibility: item.policy.visibility,
    classification: item.policy.classification,
    allowedGroups: item.policy.allowedGroups.join(', '),
  }
}

export function toItemInput(values: ItemFormValues): ItemInput {
  return {
    title: values.title.trim(),
    content: values.content,
    fieldValues: givenValues(values.fields),
    policy: {
      visibility: values.visibility,
      classification: values.classification,
      allowedGroups: values.visibility === 'GROUPS' ? parseGroups(values.allowedGroups) : [],
    },
  }
}

/** Where a server field error belongs in the form: its path, or undefined if it has none. */
export function formPathOf(
  error: FieldError,
  type: KnowledgeType | undefined,
): 'title' | `fields.${string}` | undefined {
  if (error.field === 'title') return 'title'
  if (type?.fields.some((field) => field.key === error.field)) return `fields.${error.field}`
  return undefined
}
