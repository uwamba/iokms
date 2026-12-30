import { useState, type ReactNode } from 'react'

import { cn } from '@/lib/utils'

import { niceMax, type Part } from './chartData'

/**
 * Small charts drawn with HTML and CSS, following the dataviz method: one series in slot 1,
 * states in the fixed status palette with an icon and a label, thin marks with 4px rounded
 * ends and 2px gaps, recessive grid, a tooltip on hover and a table view for every chart.
 */

const DAY = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short' })
const SHORT = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short' })
const dateOf = (iso: string) => new Date(`${iso}T00:00:00`)

export function QuestionsChart({
  days,
}: {
  readonly days: readonly { date: string; count: number }[]
}) {
  const [hover, setHover] = useState<number | null>(null)
  const top = niceMax(Math.max(0, ...days.map((day) => day.count)))
  const total = days.reduce((sum, day) => sum + day.count, 0)
  const busiest = days.reduce<{ date: string; count: number } | undefined>(
    (best, day) => (best && best.count >= day.count ? best : day),
    undefined,
  )
  const summary =
    busiest && total > 0
      ? `${total} questions over ${days.length} days; busiest day ${DAY.format(dateOf(busiest.date))} with ${busiest.count}.`
      : 'No questions in this period.'
  const hovered = hover === null ? undefined : days[hover]

  return (
    <figure className="space-y-3">
      <div className="relative pl-8">
        <div
          role="img"
          aria-label={`Bar chart of questions per day. ${summary}`}
          className="relative flex h-48 items-end gap-[2px]"
          onMouseLeave={() => {
            setHover(null)
          }}
        >
          {/* Recessive grid: three lines, labelled on the left. */}
          {[top, top / 2, 0].map((value, i) => (
            <div
              key={value}
              aria-hidden="true"
              className="pointer-events-none absolute right-0 left-0 border-t border-border/70 text-[10px] text-muted-foreground"
              style={{ top: `${i * 50}%` }}
            >
              <span className="absolute -top-2 -left-8 w-6 text-right tabular-nums">{value}</span>
            </div>
          ))}
          {days.map((day, index) => (
            <div
              key={day.date}
              className="group relative flex h-full flex-1 items-end"
              onMouseEnter={() => {
                setHover(index)
              }}
            >
              <div
                className={cn(
                  'w-full rounded-t-[4px] transition-opacity',
                  hover !== null && hover !== index && 'opacity-40',
                )}
                style={{
                  height: `${(day.count / top) * 100}%`,
                  minHeight: day.count > 0 ? 2 : 0,
                  background: 'var(--series-1)',
                }}
              />
            </div>
          ))}
          {hovered && hover !== null && (
            <div
              aria-hidden="true"
              className="pointer-events-none absolute -top-2 z-10 -translate-x-1/2 -translate-y-full rounded-lg border bg-popover px-3 py-1.5 text-xs whitespace-nowrap text-popover-foreground shadow-lift"
              style={{ left: `${((hover + 0.5) / days.length) * 100}%` }}
            >
              <span className="block text-muted-foreground">
                {DAY.format(dateOf(hovered.date))}
              </span>
              <span className="font-semibold tabular-nums">{hovered.count}</span> questions
            </div>
          )}
        </div>
        <div aria-hidden="true" className="mt-2 flex text-[10px] text-muted-foreground">
          {days.map((day, index) => (
            <span key={day.date} className="flex-1 overflow-visible text-left whitespace-nowrap">
              {index % 7 === 0 ? SHORT.format(dateOf(day.date)) : ''}
            </span>
          ))}
        </div>
      </div>
      <figcaption className="text-sm text-muted-foreground">{summary}</figcaption>
      <TableView caption="Questions per day" headers={['Day', 'Questions']}>
        {days.map((day) => (
          <tr key={day.date}>
            <td className="py-1 pr-6">{DAY.format(dateOf(day.date))}</td>
            <td className="py-1 text-right tabular-nums">{day.count}</td>
          </tr>
        ))}
      </TableView>
    </figure>
  )
}

const percentOf = (value: number, total: number) =>
  total === 0 ? 0 : Math.round((value / total) * 100)

/** Part of a whole as one segmented bar, with a legend that names every part. */
export function SegmentedBar({
  parts,
  label,
}: {
  readonly parts: readonly Part[]
  readonly label: string
}) {
  const total = parts.reduce((sum, part) => sum + part.value, 0)
  const summary = parts
    .map((part) => `${part.label} ${part.value} (${percentOf(part.value, total)}%)`)
    .join(', ')
  return (
    <figure className="space-y-4">
      <div role="img" aria-label={`${label}: ${summary}.`} className="flex h-3 gap-[2px]">
        {total === 0 ? (
          <div className="h-full w-full rounded-[4px] bg-muted" />
        ) : (
          parts
            .filter((part) => part.value > 0)
            .map((part, index, shown) => (
              <div
                key={part.key}
                title={`${part.label}: ${part.value}`}
                className={cn(
                  'h-full',
                  index === 0 && 'rounded-l-[4px]',
                  index === shown.length - 1 && 'rounded-r-[4px]',
                )}
                style={{ width: `${(part.value / total) * 100}%`, background: part.color }}
              />
            ))
        )}
      </div>
      <ul className="space-y-2">
        {parts.map((part) => (
          <li key={part.key} className="flex items-center gap-2 text-sm">
            <span aria-hidden="true" className="shrink-0" style={{ color: part.color }}>
              {part.icon}
            </span>
            <span className="mr-auto">{part.label}</span>
            <span className="font-semibold tabular-nums">{part.value}</span>
            <span className="w-10 text-right text-xs text-muted-foreground tabular-nums">
              {percentOf(part.value, total)}%
            </span>
          </li>
        ))}
      </ul>
    </figure>
  )
}

/** One horizontal bar per category, the value at the end; the label carries the identity. */
export function BarList({
  rows,
  label,
}: {
  readonly rows: readonly { key: string; label: ReactNode; value: number; color: string }[]
  readonly label: string
}) {
  const top = Math.max(1, ...rows.map((row) => row.value))
  return (
    <ul aria-label={label} className="space-y-3">
      {rows.map((row) => (
        <li key={row.key} className="grid grid-cols-[9rem_1fr_2.5rem] items-center gap-3 text-sm">
          <span className="truncate">{row.label}</span>
          <span aria-hidden="true" className="h-2 rounded-[4px] bg-muted">
            <span
              className="block h-full rounded-[4px]"
              style={{ width: `${(row.value / top) * 100}%`, background: row.color }}
            />
          </span>
          <span className="text-right font-semibold tabular-nums">{row.value}</span>
        </li>
      ))}
    </ul>
  )
}

export function TableView({
  caption,
  headers,
  children,
}: {
  readonly caption: string
  readonly headers: readonly [string, string]
  readonly children: ReactNode
}) {
  return (
    <details className="text-sm">
      <summary className="cursor-pointer text-muted-foreground hover:text-foreground">
        Show as table
      </summary>
      <div className="mt-2 max-h-64 overflow-y-auto rounded-xl border p-3">
        <table className="w-full">
          <caption className="sr-only">{caption}</caption>
          <thead>
            <tr className="text-left text-xs text-muted-foreground">
              <th scope="col" className="pb-1 font-medium">
                {headers[0]}
              </th>
              <th scope="col" className="pb-1 text-right font-medium">
                {headers[1]}
              </th>
            </tr>
          </thead>
          <tbody>{children}</tbody>
        </table>
      </div>
    </details>
  )
}
