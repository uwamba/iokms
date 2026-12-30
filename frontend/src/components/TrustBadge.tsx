import { ShieldAlert, ShieldCheck, ShieldQuestion } from 'lucide-react'

import type { TrustBadgeValue } from '@/features/ask/api'
import { cn } from '@/lib/utils'

const LOOK: Readonly<
  Record<TrustBadgeValue, { label: string; icon: typeof ShieldCheck; pill: string; bar: string }>
> = {
  HIGH: {
    label: 'High trust',
    icon: ShieldCheck,
    pill: 'bg-emerald-50 text-emerald-800 ring-emerald-200 dark:bg-emerald-400/10 dark:text-emerald-300 dark:ring-emerald-400/30',
    bar: 'bg-emerald-500',
  },
  MEDIUM: {
    label: 'Medium trust',
    icon: ShieldQuestion,
    pill: 'bg-amber-50 text-amber-800 ring-amber-200 dark:bg-amber-400/10 dark:text-amber-300 dark:ring-amber-400/30',
    bar: 'bg-amber-500',
  },
  LOW: {
    label: 'Low trust',
    icon: ShieldAlert,
    pill: 'bg-red-50 text-red-800 ring-red-200 dark:bg-red-400/10 dark:text-red-300 dark:ring-red-400/30',
    bar: 'bg-red-500',
  },
}

interface TrustBadgeProps {
  readonly badge: TrustBadgeValue
  readonly value: number
  /** Also draw a small bar of the score under the label. */
  readonly withBar?: boolean
}

/** The trust label of spec D2 §5: high, medium or low, with the score as a percentage. */
export function TrustBadge({ badge, value, withBar = false }: TrustBadgeProps) {
  const { label, icon: Icon, pill, bar } = LOOK[badge]
  const percent = Math.round(value * 100)
  return (
    <span className="inline-flex flex-col items-end gap-1">
      <span
        className={cn(
          'inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset',
          pill,
        )}
      >
        <Icon aria-hidden="true" className="size-3.5" />
        {label} · {percent}%
      </span>
      {withBar && (
        <span aria-hidden="true" className="h-1 w-24 overflow-hidden rounded-full bg-muted">
          <span className={cn('block h-full rounded-full', bar)} style={{ width: `${percent}%` }} />
        </span>
      )}
    </span>
  )
}
