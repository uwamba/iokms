import {
  CircleCheck,
  CircleX,
  SearchX,
  ShieldAlert,
  ShieldCheck,
  ShieldQuestion,
} from 'lucide-react'
import type { ReactNode } from 'react'

/** A round step above the largest value, for gridlines at 0, half and the top. */
export function niceMax(max: number): number {
  if (max <= 4) return 4
  const magnitude = 10 ** Math.floor(Math.log10(max))
  const step = [1, 2, 2.5, 5, 10].find((candidate) => candidate * magnitude >= max) ?? 10
  return step * magnitude
}

export interface Part {
  readonly key: string
  readonly label: string
  readonly value: number
  readonly color: string
  readonly icon: ReactNode
}

/** Status colours are fixed (never themed) and always come with an icon and a label. */
export const outcomeParts = (outcomes: {
  answered: number
  nothingFound: number
  failed: number
}): Part[] => [
  {
    key: 'answered',
    label: 'Answered',
    value: outcomes.answered,
    color: 'var(--status-good)',
    icon: <CircleCheck className="size-4" />,
  },
  {
    key: 'nothingFound',
    label: 'Nothing found',
    value: outcomes.nothingFound,
    color: 'var(--status-warning)',
    icon: <SearchX className="size-4" />,
  },
  {
    key: 'failed',
    label: 'Failed',
    value: outcomes.failed,
    color: 'var(--status-critical)',
    icon: <CircleX className="size-4" />,
  },
]

export const trustRows = (badges: { HIGH: number; MEDIUM: number; LOW: number }) => [
  {
    key: 'HIGH',
    label: (
      <span className="flex items-center gap-1.5">
        <ShieldCheck
          aria-hidden="true"
          className="size-4"
          style={{ color: 'var(--status-good)' }}
        />
        High trust
      </span>
    ),
    value: badges.HIGH,
    color: 'var(--status-good)',
  },
  {
    key: 'MEDIUM',
    label: (
      <span className="flex items-center gap-1.5">
        <ShieldQuestion
          aria-hidden="true"
          className="size-4"
          style={{ color: 'var(--status-warning)' }}
        />
        Medium trust
      </span>
    ),
    value: badges.MEDIUM,
    color: 'var(--status-warning)',
  },
  {
    key: 'LOW',
    label: (
      <span className="flex items-center gap-1.5">
        <ShieldAlert
          aria-hidden="true"
          className="size-4"
          style={{ color: 'var(--status-critical)' }}
        />
        Low trust
      </span>
    ),
    value: badges.LOW,
    color: 'var(--status-critical)',
  },
]
