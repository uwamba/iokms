import { useQuery } from '@tanstack/react-query'
import { z } from 'zod'

import { useApi } from '@/api/useApi'
import { CLASSIFICATIONS } from '@/lib/access'

/** GET /api/me: the signed-in user, roles and clearance (spec D6 §1). */
export const meSchema = z.object({
  id: z.string(),
  username: z.string(),
  displayName: z.string(),
  department: z.string(),
  roles: z.array(z.string()),
  clearance: z.enum(CLASSIFICATIONS),
})

export type Me = z.infer<typeof meSchema>

export const meQueryKey = ['me'] as const

export function useMe() {
  const api = useApi()
  return useQuery({
    queryKey: meQueryKey,
    queryFn: () => api.get('/me', meSchema),
  })
}
