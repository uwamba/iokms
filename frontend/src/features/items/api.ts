import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { z } from 'zod'

import { useApi } from '@/api/useApi'
import { CLASSIFICATIONS, VISIBILITIES } from '@/lib/access'

/** The five lifecycle states (backend `ItemStatus`). */
export const ITEM_STATUSES = [
  'DRAFT',
  'IN_REVIEW',
  'PUBLISHED',
  'DUE_FOR_REVIEW',
  'ARCHIVED',
] as const
export type ItemStatus = (typeof ITEM_STATUSES)[number]

export const policySchema = z.object({
  visibility: z.enum(VISIBILITIES),
  classification: z.enum(CLASSIFICATIONS),
  allowedGroups: z.array(z.string()),
})

export const versionSchema = z.object({
  number: z.number().int().positive(),
  content: z.string(),
  fieldValues: z.record(z.string(), z.string()),
})

export const itemSummarySchema = z.object({
  id: z.string(),
  title: z.string(),
  typeId: z.string(),
  typeName: z.string(),
  status: z.enum(ITEM_STATUSES),
  ownerId: z.string(),
  ownerName: z.string(),
  updatedAt: z.string(),
})

export const itemPageSchema = z.object({
  items: z.array(itemSummarySchema),
  total: z.number().int().nonnegative(),
})

export const itemDetailSchema = itemSummarySchema.extend({
  revision: z.number().int().nonnegative(),
  policy: policySchema,
  published: versionSchema.nullable(),
  draft: versionSchema.nullable(),
})

export type Policy = z.infer<typeof policySchema>
export type Version = z.infer<typeof versionSchema>
export type ItemSummary = z.infer<typeof itemSummarySchema>
export type ItemPage = z.infer<typeof itemPageSchema>
export type ItemDetail = z.infer<typeof itemDetailSchema>

export interface ItemInput {
  readonly title: string
  readonly content: string
  readonly fieldValues: Record<string, string>
  readonly policy: Policy
}

export type ItemTransition = 'submit' | 'approve' | 'reject'

export const itemKeys = {
  all: ['items'] as const,
  list: (status: ItemStatus | undefined, page: number) =>
    ['items', 'list', status ?? 'ALL', page] as const,
  detail: (id: string) => ['items', 'detail', id] as const,
  reviews: ['items', 'reviews'] as const,
}

/** Items per page, as the backend's default (GET /api/items?page=&size=). */
export const ITEMS_PAGE_SIZE = 20

export function useItems(status: ItemStatus | undefined, page = 0) {
  const api = useApi()
  const query = new URLSearchParams({ page: String(page), size: String(ITEMS_PAGE_SIZE) })
  if (status) query.set('status', status)
  return useQuery({
    queryKey: itemKeys.list(status, page),
    queryFn: () => api.get(`/items?${query.toString()}`, itemPageSchema),
    placeholderData: keepPreviousData,
  })
}

export function useItem(id: string) {
  const api = useApi()
  return useQuery({
    queryKey: itemKeys.detail(id),
    queryFn: () => api.get(`/items/${encodeURIComponent(id)}`, itemDetailSchema),
  })
}

export function useReviews() {
  const api = useApi()
  return useQuery({
    queryKey: itemKeys.reviews,
    queryFn: () => api.get('/reviews', itemPageSchema),
  })
}

/** After any change, keep the changed item and refresh every list. */
function useOnItemChanged() {
  const queryClient = useQueryClient()
  return (item: ItemDetail) => {
    queryClient.setQueryData(itemKeys.detail(item.id), item)
    void queryClient.invalidateQueries({ queryKey: itemKeys.all, refetchType: 'active' })
  }
}

export function useCreateItem() {
  const api = useApi()
  const onChanged = useOnItemChanged()
  return useMutation({
    mutationFn: (input: ItemInput & { typeId: string }) =>
      api.post('/items', input, itemDetailSchema),
    onSuccess: onChanged,
  })
}

export function useUpdateItem(id: string) {
  const api = useApi()
  const onChanged = useOnItemChanged()
  return useMutation({
    mutationFn: (input: ItemInput & { revision: number }) =>
      api.put(`/items/${encodeURIComponent(id)}`, input, itemDetailSchema),
    onSuccess: onChanged,
  })
}

export function useItemTransition() {
  const api = useApi()
  const onChanged = useOnItemChanged()
  return useMutation({
    mutationFn: ({ id, action }: { id: string; action: ItemTransition }) =>
      api.post(`/items/${encodeURIComponent(id)}/${action}`, {}, itemDetailSchema),
    onSuccess: onChanged,
  })
}
