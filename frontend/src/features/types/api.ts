import { useQuery } from '@tanstack/react-query'
import { z } from 'zod'

import { useApi } from '@/api/useApi'

/** The kinds of value a department-defined field can hold (backend `FieldType`). */
export const FIELD_TYPES = ['TEXT', 'NUMBER', 'DATE', 'CHOICE', 'PERSON', 'LINK', 'FILE'] as const
export type FieldType = (typeof FIELD_TYPES)[number]

export const fieldDefinitionSchema = z.object({
  key: z.string(),
  label: z.string(),
  type: z.enum(FIELD_TYPES),
  required: z.boolean(),
  choices: z.array(z.string()),
})

export const knowledgeTypeSchema = z.object({
  id: z.string(),
  departmentId: z.string(),
  name: z.string(),
  reviewCycleDays: z.number().int().positive(),
  fields: z.array(fieldDefinitionSchema),
})

export type FieldDefinition = z.infer<typeof fieldDefinitionSchema>
export type KnowledgeType = z.infer<typeof knowledgeTypeSchema>

export const typesQueryKey = ['types'] as const

/** GET /api/types: the knowledge types this user may use. */
export function useTypes() {
  const api = useApi()
  return useQuery({
    queryKey: typesQueryKey,
    queryFn: () => api.get('/types', z.array(knowledgeTypeSchema)),
    staleTime: 5 * 60_000,
  })
}
