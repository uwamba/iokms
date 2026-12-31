import { CalendarX2, CircleCheck, Library, MessagesSquare, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'

import { ErrorMessage } from '@/components/ErrorMessage'
import { PageHeader } from '@/components/PageHeader'
import { TableSkeleton } from '@/components/TableSkeleton'

import { ITEM_STATUSES } from '../items/api'
import { STATUS_LABELS } from '../items/lifecycle'
import { useAnalytics, type Analytics } from './api'
import { FeatureUnavailable } from './FeatureUnavailable'
import { isMissingEndpoint, requestIdOf } from './missingEndpoint'
import { outcomeParts, trustRows } from './chartData'
import { BarList, QuestionsChart, SegmentedBar } from './charts'

/** Usage and stale knowledge for administrators (spec D6: GET /api/analytics). */
export function AnalyticsPage() {
  const analytics = useAnalytics(30)
  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Administration"
        title="Analytics"
        description="How people use IOKMS, how well it answers, and which knowledge needs attention."
      />
      {analytics.isPending && <TableSkeleton label="Loading analytics" />}
      {analytics.isError &&
        (isMissingEndpoint(analytics.error) ? (
          <FeatureUnavailable
            feature="Analytics"
            endpoint="GET /api/analytics"
            requestId={requestIdOf(analytics.error)}
          />
        ) : (
          <ErrorMessage error={analytics.error} onRetry={() => void analytics.refetch()} />
        ))}
      {analytics.isSuccess && <AnalyticsView data={analytics.data} />}
    </div>
  )
}

function AnalyticsView({ data }: { readonly data: Analytics }) {
  const asked = data.outcomes.answered + data.outcomes.nothingFound + data.outcomes.failed
  const answerRate = asked === 0 ? '–' : `${Math.round((data.outcomes.answered / asked) * 100)}%`
  const published = data.itemsByStatus.PUBLISHED + data.itemsByStatus.DUE_FOR_REVIEW

  return (
    <div className="space-y-6">
      <section aria-label="Key figures" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Figure
          icon={MessagesSquare}
          label={`Questions, last ${data.periodDays} days`}
          value={asked}
        />
        <Figure icon={CircleCheck} label="Answered with sources" value={answerRate} />
        <Figure icon={Library} label="Published items" value={published} />
        <Figure
          icon={CalendarX2}
          label="Overdue for review"
          value={data.overdueItems.length}
          warn={data.overdueItems.length > 0}
        />
      </section>

      <Panel title="Questions per day">
        <QuestionsChart days={data.questionsPerDay} />
      </Panel>

      <div className="grid gap-6 lg:grid-cols-2">
        <Panel title="Answer outcomes">
          <SegmentedBar label="Answer outcomes" parts={outcomeParts(data.outcomes)} />
        </Panel>
        <Panel title="Trust of published knowledge">
          <BarList label="Published items by trust" rows={trustRows(data.trustBadges)} />
        </Panel>
      </div>

      <div className="grid gap-6 lg:grid-cols-[1fr_1.4fr]">
        <Panel title="Items by status">
          <BarList
            label="Items by status"
            rows={ITEM_STATUSES.map((status) => ({
              key: status,
              label: STATUS_LABELS[status],
              value: data.itemsByStatus[status],
              color: 'var(--series-1)',
            }))}
          />
        </Panel>
        <Panel title="Overdue for review">
          {data.overdueItems.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              Every published item is within its review cycle.
            </p>
          ) : (
            <table className="w-full text-sm">
              <caption className="sr-only">Items overdue for review, most overdue first</caption>
              <thead>
                <tr className="border-b text-left text-xs text-muted-foreground">
                  <th scope="col" className="pb-2 font-medium">
                    Item
                  </th>
                  <th scope="col" className="pb-2 font-medium">
                    Owner
                  </th>
                  <th scope="col" className="pb-2 text-right font-medium">
                    Overdue
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y">
                {[...data.overdueItems]
                  .sort((a, b) => b.daysOverdue - a.daysOverdue)
                  .map((item) => (
                    <tr key={item.id}>
                      <td className="py-2.5">
                        <Link to={`/items/${item.id}`} className="font-medium hover:underline">
                          {item.title}
                        </Link>
                      </td>
                      <td className="py-2.5 text-muted-foreground">{item.ownerName}</td>
                      <td className="py-2.5 text-right whitespace-nowrap tabular-nums">
                        {item.daysOverdue} days
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          )}
        </Panel>
      </div>
    </div>
  )
}

function Figure({
  icon: Icon,
  label,
  value,
  warn = false,
}: {
  readonly icon: LucideIcon
  readonly label: string
  readonly value: number | string
  readonly warn?: boolean
}) {
  return (
    <div className="flex items-center gap-4 rounded-2xl border bg-card p-5 shadow-soft">
      <span
        className={
          warn
            ? 'grid size-11 place-items-center rounded-xl bg-orange-100 text-orange-800 dark:bg-orange-400/15 dark:text-orange-300'
            : 'grid size-11 place-items-center rounded-xl bg-secondary text-secondary-foreground'
        }
      >
        <Icon aria-hidden="true" className="size-5" />
      </span>
      <span>
        <span className="block font-display text-3xl leading-none font-semibold tabular-nums">
          {value}
        </span>
        <span className="mt-1 block text-sm text-muted-foreground">{label}</span>
      </span>
    </div>
  )
}

function Panel({ title, children }: { readonly title: string; readonly children: ReactNode }) {
  return (
    <section className="space-y-4 rounded-2xl border bg-card p-6 shadow-soft">
      <h2 className="font-semibold">{title}</h2>
      {children}
    </section>
  )
}
