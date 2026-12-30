import { ChevronDown, FileText, TriangleAlert } from 'lucide-react'
import { Link } from 'react-router'

import { TrustBadge } from '@/components/TrustBadge'
import { cn } from '@/lib/utils'

import { FACTOR_LABELS, type Passage } from './api'

interface SourceCardProps {
  readonly number: number
  readonly passage: Passage
  /** undefined while the answer is still being written. */
  readonly cited: boolean | undefined
}

/** One passage the answer may use: where it is from, how far to trust it and why. */
export function SourceCard({ number, passage, cited }: SourceCardProps) {
  const { trust } = passage
  const low = trust.badge === 'LOW'

  return (
    <li
      id={`source-${passage.id}`}
      tabIndex={-1}
      className={cn(
        'group/source space-y-3 rounded-2xl border bg-card p-5 shadow-soft transition outline-none',
        'target:ring-2 target:ring-brand focus-visible:ring-2 focus-visible:ring-brand',
        cited === false && 'opacity-70',
        low && 'border-red-300 dark:border-red-400/40',
      )}
    >
      <div className="flex items-start gap-3">
        <span
          aria-hidden="true"
          className="grid size-8 shrink-0 place-items-center rounded-lg bg-secondary font-mono text-xs font-semibold text-secondary-foreground"
        >
          {number}
        </span>
        <div className="min-w-0 flex-1">
          <Link
            to={`/items/${passage.itemId}`}
            className="font-medium underline-offset-4 hover:text-primary hover:underline"
          >
            <span className="sr-only">Source {number}: </span>
            {passage.itemTitle}
          </Link>
          <p className="flex items-center gap-1 text-xs text-muted-foreground">
            <FileText aria-hidden="true" className="size-3" />
            version {passage.versionNumber}
            {cited !== undefined && (
              <span
                className={cn(
                  'ml-2 rounded-full px-2 py-px',
                  cited
                    ? 'bg-brand/15 text-teal-800 dark:text-teal-200'
                    : 'bg-muted text-muted-foreground',
                )}
              >
                {cited ? 'Cited in the answer' : 'Found, but not cited in the answer'}
              </span>
            )}
          </p>
        </div>
        <TrustBadge badge={trust.badge} value={trust.value} withBar />
      </div>

      {low && (
        <p className="flex items-center gap-2 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800 dark:bg-red-400/10 dark:text-red-200">
          <TriangleAlert aria-hidden="true" className="size-4 shrink-0" />
          Low trust: check this source before relying on it.
        </p>
      )}

      <blockquote className="border-l-2 border-brand/60 pl-3 text-sm leading-relaxed text-muted-foreground">
        {passage.excerpt}
      </blockquote>

      <details className="group/why text-sm">
        <summary className="flex cursor-pointer list-none items-center gap-1 text-muted-foreground hover:text-foreground [&::-webkit-details-marker]:hidden">
          <ChevronDown
            aria-hidden="true"
            className="size-4 transition-transform group-open/why:rotate-180"
          />
          Why this trust?
        </summary>
        <dl className="mt-3 space-y-2.5">
          {trust.factors.map((factor) => (
            <div key={factor.kind} className="grid grid-cols-[9rem_1fr_2.5rem] items-center gap-3">
              <dt className="text-foreground">{FACTOR_LABELS[factor.kind]}</dt>
              <dd className="space-y-1">
                <span
                  aria-hidden="true"
                  className="block h-1.5 overflow-hidden rounded-full bg-muted"
                >
                  <span
                    className="block h-full rounded-full bg-primary/70"
                    style={{ width: `${Math.round(factor.score * 100)}%` }}
                  />
                </span>
                <span className="block text-xs text-muted-foreground">{factor.explanation}</span>
              </dd>
              <dd className="text-right text-xs tabular-nums">{Math.round(factor.score * 100)}%</dd>
            </div>
          ))}
        </dl>
      </details>
    </li>
  )
}
