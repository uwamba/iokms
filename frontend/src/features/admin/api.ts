import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { z } from 'zod'

import { useApi } from '@/api/useApi'

import { ITEM_STATUSES } from '../items/api'
import { knowledgeTypeSchema, typesQueryKey, type FieldDefinition } from '../types/api'

export const departmentSchema = z.object({
  id: z.string(),
  name: z.string(),
  typeCount: z.number().int().nonnegative(),
})
export type Department = z.infer<typeof departmentSchema>

export interface TypeInput {
  readonly name: string
  readonly reviewCycleDays: number
  readonly fields: readonly FieldDefinition[]
}

/** The domain's BreakReason (audit/domain). */
export const BREAK_REASONS = ['SEQUENCE_GAP', 'BROKEN_LINK', 'HASH_MISMATCH'] as const

export const auditEventSchema = z.object({
  sequence: z.number().int().positive(),
  occurredAt: z.string(),
  actor: z.string(),
  actorName: z.string().nullable(),
  action: z.string(),
  subject: z.string(),
  requestId: z.string(),
})
export const auditPageSchema = z.object({
  events: z.array(auditEventSchema),
  total: z.number().int().nonnegative(),
})
/** The domain's ChainCheck. */
export const chainCheckSchema = z.object({
  eventsChecked: z.number().int().nonnegative(),
  intact: z.boolean(),
  firstBreakAt: z.number().int().nonnegative(),
  reason: z.enum(BREAK_REASONS).nullable(),
})

export type AuditEvent = z.infer<typeof auditEventSchema>
export type ChainCheck = z.infer<typeof chainCheckSchema>

const countsOf = <T extends readonly [string, ...string[]]>(keys: T) =>
  z.object(
    Object.fromEntries(keys.map((key) => [key, z.number().int().nonnegative()])) as Record<
      T[number],
      z.ZodNumber
    >,
  )

export const analyticsSchema = z.object({
  periodDays: z.number().int().positive(),
  questionsPerDay: z.array(z.object({ date: z.string(), count: z.number().int().nonnegative() })),
  outcomes: z.object({
    answered: z.number().int().nonnegative(),
    nothingFound: z.number().int().nonnegative(),
    failed: z.number().int().nonnegative(),
  }),
  itemsByStatus: countsOf(ITEM_STATUSES),
  trustBadges: countsOf(['HIGH', 'MEDIUM', 'LOW'] as const),
  overdueItems: z.array(
    z.object({
      id: z.string(),
      title: z.string(),
      ownerName: z.string(),
      dueSince: z.string(),
      daysOverdue: z.number().int().nonnegative(),
    }),
  ),
})
export type Analytics = z.infer<typeof analyticsSchema>

export const adminKeys = {
  departments: ['admin', 'departments'] as const,
  audit: (action: string, page: number) => ['admin', 'audit', action, page] as const,
  analytics: (days: number) => ['admin', 'analytics', days] as const,
}

export function useDepartments() {
  const api = useApi()
  return useQuery({
    queryKey: adminKeys.departments,
    queryFn: () => api.get('/departments', z.array(departmentSchema)),
  })
}

function useOnTypeSaved() {
  const queryClient = useQueryClient()
  return () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: typesQueryKey }),
      queryClient.invalidateQueries({ queryKey: adminKeys.departments }),
    ])
}

export function useCreateType(departmentId: string) {
  const api = useApi()
  const onSaved = useOnTypeSaved()
  return useMutation({
    mutationFn: (input: TypeInput) =>
      api.post(
        `/departments/${encodeURIComponent(departmentId)}/types`,
        input,
        knowledgeTypeSchema,
      ),
    onSuccess: onSaved,
  })
}

export function useUpdateType(typeId: string) {
  const api = useApi()
  const onSaved = useOnTypeSaved()
  return useMutation({
    mutationFn: (input: TypeInput) =>
      api.put(`/types/${encodeURIComponent(typeId)}`, input, knowledgeTypeSchema),
    onSuccess: onSaved,
  })
}

export function useAudit(action: string, page: number) {
  const api = useApi()
  const query = new URLSearchParams({ page: String(page), size: '50' })
  if (action) query.set('action', action)
  return useQuery({
    queryKey: adminKeys.audit(action, page),
    queryFn: () => api.get(`/audit?${query.toString()}`, auditPageSchema),
    placeholderData: keepPreviousData,
  })
}

/** Runs the verifier on demand: it reads the whole log, so not on every page load. */
export function useChainCheck() {
  const api = useApi()
  return useMutation({ mutationFn: () => api.get('/audit/check', chainCheckSchema) })
}

export function useAnalytics(days = 30) {
  const api = useApi()
  return useQuery({
    queryKey: adminKeys.analytics(days),
    queryFn: () => api.get(`/analytics?days=${days}`, analyticsSchema),
  })
}
