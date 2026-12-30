import { z } from 'zod'

/** The backend's trust model (trust/domain): badge thresholds 0.75 and 0.50. */
export const TRUST_BADGES = ['HIGH', 'MEDIUM', 'LOW'] as const
export const FACTOR_KINDS = [
  'FRESHNESS',
  'VERIFICATION',
  'SOURCE_AUTHORITY',
  'USAGE_FEEDBACK',
  'COMPLETENESS',
] as const

export const trustSchema = z.object({
  value: z.number().min(0).max(1),
  badge: z.enum(TRUST_BADGES),
  factors: z.array(
    z.object({
      kind: z.enum(FACTOR_KINDS),
      score: z.number().min(0).max(1),
      explanation: z.string(),
    }),
  ),
})

export const passageSchema = z.object({
  id: z.string(),
  itemId: z.string(),
  itemTitle: z.string(),
  versionNumber: z.number().int().positive(),
  excerpt: z.string(),
  score: z.number(),
  trust: trustSchema,
})

/** The three events of spec D6 §2. */
export const sourcesEventSchema = z.object({ passages: z.array(passageSchema) })
export const tokenEventSchema = z.object({ text: z.string() })
export const doneEventSchema = z.object({
  citations: z.array(z.string()),
  removedCitations: z.number().int().nonnegative(),
  warnings: z.array(z.string()),
})

export type Trust = z.infer<typeof trustSchema>
export type TrustBadgeValue = Trust['badge']
export type FactorKind = Trust['factors'][number]['kind']
/** Names of the five trust factors as users read them. */
export const FACTOR_LABELS: Readonly<Record<FactorKind, string>> = {
  FRESHNESS: 'Freshness',
  VERIFICATION: 'Verification',
  SOURCE_AUTHORITY: 'Source authority',
  USAGE_FEEDBACK: 'Usage feedback',
  COMPLETENESS: 'Completeness',
}

export type Passage = z.infer<typeof passageSchema>
export type DoneEvent = z.infer<typeof doneEventSchema>
