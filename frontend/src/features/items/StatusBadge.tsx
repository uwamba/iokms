import { cn } from '@/lib/utils'

import type { ItemStatus } from './api'
import { STATUS_LABELS } from './lifecycle'

const STYLES: Readonly<Record<ItemStatus, { pill: string; dot: string }>> = {
  DRAFT: {
    pill: 'bg-slate-100 text-slate-700 ring-slate-200 dark:bg-slate-500/15 dark:text-slate-300 dark:ring-slate-500/30',
    dot: 'bg-slate-400',
  },
  IN_REVIEW: {
    pill: 'bg-amber-50 text-amber-800 ring-amber-200 dark:bg-amber-400/10 dark:text-amber-300 dark:ring-amber-400/30',
    dot: 'bg-amber-500',
  },
  PUBLISHED: {
    pill: 'bg-emerald-50 text-emerald-800 ring-emerald-200 dark:bg-emerald-400/10 dark:text-emerald-300 dark:ring-emerald-400/30',
    dot: 'bg-emerald-500',
  },
  DUE_FOR_REVIEW: {
    pill: 'bg-orange-50 text-orange-800 ring-orange-200 dark:bg-orange-400/10 dark:text-orange-300 dark:ring-orange-400/30',
    dot: 'bg-orange-500',
  },
  ARCHIVED: {
    pill: 'bg-zinc-100 text-zinc-500 ring-zinc-200 dark:bg-zinc-500/15 dark:text-zinc-400 dark:ring-zinc-500/30',
    dot: 'bg-zinc-400',
  },
}

/** Status as a pill with a coloured dot; the word carries the meaning, not the colour. */
export function StatusBadge({ status }: { readonly status: ItemStatus }) {
  const style = STYLES[status]
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset',
        style.pill,
      )}
    >
      <span aria-hidden="true" className={cn('size-1.5 rounded-full', style.dot)} />
      {STATUS_LABELS[status]}
    </span>
  )
}
