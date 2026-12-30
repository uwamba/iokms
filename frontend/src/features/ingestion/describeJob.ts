import { plural } from '@/lib/format'

import { PIPELINE_STEPS, type IngestionJob, type PipelineStep } from './api'

export const STEP_LABELS: Readonly<Record<PipelineStep, string>> = {
  FETCH: 'Load file',
  PARSE: 'Extract text',
  SCREEN: 'Safety check',
  CHUNK: 'Split into passages',
  EMBED: 'Make vectors',
  INDEX: 'Store for search',
}

export type JobTone = 'waiting' | 'working' | 'done' | 'retrying' | 'stopped'
export type StepState = 'done' | 'current' | 'failed' | 'pending'

export interface JobDescription {
  readonly badge: string
  readonly tone: JobTone
  readonly message: string
  readonly steps: readonly { step: PipelineStep; label: string; state: StepState }[]
}

const BADGES: Readonly<Record<IngestionJob['status'], [string, JobTone]>> = {
  QUEUED: ['Queued', 'waiting'],
  RUNNING: ['Processing', 'working'],
  SUCCEEDED: ['Done', 'done'],
  FAILED: ['Retrying', 'retrying'],
  DEAD_LETTER: ['Needs an administrator', 'stopped'],
}

function messageOf(job: IngestionJob, stepNumber: number, stepLabel: string): string {
  // The sentence adds its own full stop, so a trailing one in the server's words is dropped.
  const reason = job.error ? `: ${job.error.trim().replace(/[.!]+$/, '')}` : ''
  switch (job.status) {
    case 'QUEUED':
      return 'Waiting in the queue.'
    case 'RUNNING':
      return `Step ${stepNumber} of ${PIPELINE_STEPS.length}: ${stepLabel}.`
    case 'SUCCEEDED':
      return `Done: ${plural(job.chunkCount ?? 0, 'passage')} indexed. They are searchable while this item's version is published.`
    case 'FAILED':
      return `Attempt ${job.attempts} of ${job.maxAttempts} failed at “${stepLabel}”${reason}. It will be retried shortly.`
    case 'DEAD_LETTER':
      return `Stopped after ${job.attempts} attempts at “${stepLabel}”${reason}. An administrator has been notified; the original file is kept.`
  }
}

/** What to show for a job: badge, sentence and the state of each of the six steps. */
export function describeJob(job: IngestionJob): JobDescription {
  const [badge, tone] = BADGES[job.status]
  const index = job.step ? PIPELINE_STEPS.indexOf(job.step) : -1
  const stopped = job.status === 'FAILED' || job.status === 'DEAD_LETTER'

  const steps = PIPELINE_STEPS.map((step, i) => {
    let state: StepState = 'pending'
    if (job.status === 'SUCCEEDED' || i < index) state = 'done'
    else if (i === index) state = stopped ? 'failed' : 'current'
    return { step, label: STEP_LABELS[step], state }
  })

  const stepLabel = job.step ? STEP_LABELS[job.step] : ''
  return { badge, tone, message: messageOf(job, index + 1, stepLabel), steps }
}
