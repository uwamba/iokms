import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { z } from 'zod'

import { useApi } from '@/api/useApi'

/** Job states (docs/api-contract.md): FAILED will be retried, DEAD_LETTER will not. */
export const JOB_STATUSES = ['QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED', 'DEAD_LETTER'] as const
export type JobStatus = (typeof JOB_STATUSES)[number]

/** The six pipeline steps, in order (spec D3 §3). */
export const PIPELINE_STEPS = ['FETCH', 'PARSE', 'SCREEN', 'CHUNK', 'EMBED', 'INDEX'] as const
export type PipelineStep = (typeof PIPELINE_STEPS)[number]

export const ingestionJobSchema = z.object({
  id: z.string(),
  /** Missing on servers before the "Reading uploaded files" addition: Open and Read are hidden. */
  fileId: z.string().optional(),
  contentType: z.string().optional(),
  itemId: z.string(),
  fileName: z.string(),
  sizeBytes: z.number().int().nonnegative(),
  status: z.enum(JOB_STATUSES),
  step: z.enum(PIPELINE_STEPS).nullable(),
  attempts: z.number().int().nonnegative(),
  maxAttempts: z.number().int().positive(),
  error: z.string().nullable(),
  chunkCount: z.number().int().nonnegative().nullable(),
  createdAt: z.string(),
  updatedAt: z.string(),
})

export const uploadAcceptedSchema = z.object({
  jobId: z.string(),
  fileId: z.string(),
  fileName: z.string(),
})

export type IngestionJob = z.infer<typeof ingestionJobSchema>
export type UploadAccepted = z.infer<typeof uploadAcceptedSchema>

/** A job still moving: the page keeps checking it. */
export function isActive(job: IngestionJob): boolean {
  return job.status === 'QUEUED' || job.status === 'RUNNING' || job.status === 'FAILED'
}

export const POLL_INTERVAL_MS = 2000

export const ingestionKeys = {
  forItem: (itemId: string) => ['ingestions', 'item', itemId] as const,
}

/** The item's jobs; checked every 2 s while any job is active, then no more. */
export function useItemIngestions(itemId: string, pollMs: number = POLL_INTERVAL_MS) {
  const api = useApi()
  return useQuery({
    queryKey: ingestionKeys.forItem(itemId),
    queryFn: () =>
      api.get(`/items/${encodeURIComponent(itemId)}/ingestions`, z.array(ingestionJobSchema)),
    refetchInterval: (query) => (query.state.data?.some(isActive) ? pollMs : false),
  })
}

/** POST the file; the answer (202) comes once it is stored and queued, before processing. */
export function useUploadFile(itemId: string) {
  const api = useApi()
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (file: File) => {
      const form = new FormData()
      form.append('file', file)
      return api.upload(`/items/${encodeURIComponent(itemId)}/files`, form, uploadAcceptedSchema)
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ingestionKeys.forItem(itemId) }),
  })
}

/** One passage cut from a file by the pipeline (GET /files/{fileId}/passages). */
export const passageSchema = z.object({
  index: z.number().int().nonnegative(),
  heading: z.string().nullable(),
  text: z.string(),
})
export type FilePassage = z.infer<typeof passageSchema>

/** The knowledge extracted from a file; loaded only when the reader opens it. */
export function useFilePassages(fileId: string | undefined, enabled: boolean) {
  const api = useApi()
  return useQuery({
    queryKey: ['files', fileId, 'passages'],
    queryFn: () =>
      api.get(`/files/${encodeURIComponent(fileId ?? '')}/passages`, z.array(passageSchema)),
    enabled: enabled && fileId !== undefined,
  })
}
