import { Check, Circle, LoaderCircle, X } from 'lucide-react'

import { Badge } from '@/components/ui/badge'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

import type { IngestionJob } from './api'
import { describeJob, type JobTone, type StepState } from './describeJob'
import { formatBytes } from './fileRules'

const TONE_STYLES: Readonly<Record<JobTone, string>> = {
  waiting:
    'border-slate-300 bg-slate-100 text-slate-800 dark:border-slate-500/40 dark:bg-slate-500/15 dark:text-slate-300',
  working:
    'border-sky-300 bg-sky-50 text-sky-900 dark:border-sky-400/40 dark:bg-sky-400/10 dark:text-sky-200',
  done: 'border-emerald-300 bg-emerald-50 text-emerald-900 dark:border-emerald-400/40 dark:bg-emerald-400/10 dark:text-emerald-200',
  retrying:
    'border-amber-300 bg-amber-50 text-amber-900 dark:border-amber-400/40 dark:bg-amber-400/10 dark:text-amber-200',
  stopped:
    'border-red-300 bg-red-50 text-red-900 dark:border-red-400/40 dark:bg-red-400/10 dark:text-red-200',
}

const STEP_ICONS: Readonly<Record<StepState, typeof Check>> = {
  done: Check,
  current: LoaderCircle,
  failed: X,
  pending: Circle,
}

const STEP_STYLES: Readonly<Record<StepState, string>> = {
  done: 'text-emerald-700 dark:text-emerald-300',
  current: 'text-sky-700 dark:text-sky-300 font-medium',
  failed: 'text-red-700 dark:text-red-300 font-medium',
  pending: 'text-muted-foreground',
}

const STATE_WORDS: Readonly<Record<StepState, string>> = {
  done: 'done',
  current: 'in progress',
  failed: 'failed',
  pending: 'not started',
}

/** One ingestion job: file, badge, the six steps and a sentence screen readers announce. */
export function IngestionStatus({ job }: { readonly job: IngestionJob }) {
  const { badge, tone, message, steps } = describeJob(job)

  return (
    <li className="space-y-3 rounded-xl border bg-background/60 p-4">
      <div className="flex flex-wrap items-center gap-2">
        <span className="font-medium break-all">{job.fileName}</span>
        <span className="text-sm text-muted-foreground">{formatBytes(job.sizeBytes)}</span>
        <Badge variant="outline" className={cn('ml-auto', TONE_STYLES[tone])}>
          {badge}
        </Badge>
      </div>
      <ol
        aria-label={`Processing steps for ${job.fileName}`}
        className="flex flex-wrap gap-x-4 gap-y-1"
      >
        {steps.map(({ step, label, state }) => {
          const Icon = STEP_ICONS[state]
          return (
            <li
              key={step}
              aria-current={state === 'current' ? 'step' : undefined}
              className={cn('flex items-center gap-1 text-xs', STEP_STYLES[state])}
            >
              <Icon
                aria-hidden="true"
                className={cn('size-3.5', state === 'current' && 'animate-spin')}
              />
              {label}
              <span className="sr-only">({STATE_WORDS[state]})</span>
            </li>
          )
        })}
      </ol>
      <p role="status" className="text-sm">
        {message}
      </p>
      <p className="text-xs text-muted-foreground">Uploaded {formatDateTime(job.createdAt)}</p>
    </li>
  )
}
