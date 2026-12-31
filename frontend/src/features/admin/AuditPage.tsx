import {
  ChevronLeft,
  ChevronRight,
  Fingerprint,
  ScrollText,
  Search,
  ShieldCheck,
  ShieldX,
} from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'

import { EmptyState } from '@/components/EmptyState'
import { ErrorMessage } from '@/components/ErrorMessage'
import { PageHeader } from '@/components/PageHeader'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Button } from '@/components/ui/button'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

import { useAudit, useChainCheck, type ChainCheck } from './api'
import { describeChainCheck } from './describeChainCheck'
import { FeatureUnavailable } from './FeatureUnavailable'
import { isMissingEndpoint, requestIdOf } from './missingEndpoint'

const PAGE_SIZE = 50
const HEAD =
  'px-4 py-3 text-left text-xs font-medium tracking-wider text-muted-foreground uppercase'

/** The append-only audit log and its tamper check (spec D5 §5). */
export function AuditPage() {
  const [params, setParams] = useSearchParams()
  const action = params.get('action') ?? ''
  const page = Math.max(0, Number(params.get('page') ?? '0') || 0)
  const audit = useAudit(action, page)
  const check = useChainCheck()
  const [filter, setFilter] = useState(action)

  const go = (next: { action?: string; page?: number }) => {
    const query: Record<string, string> = {}
    const nextAction = next.action ?? action
    const nextPage = next.page ?? page
    if (nextAction) query.action = nextAction
    if (nextPage > 0) query.page = String(nextPage)
    setParams(query, { replace: true })
  }

  const total = audit.data?.total ?? 0
  const lastPage = Math.max(0, Math.ceil(total / PAGE_SIZE) - 1)

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Administration"
        title="Audit log"
        description="Every change and question is recorded in a hash chain. Changing or removing any event breaks every hash after it."
      />

      <section
        aria-labelledby="verify-heading"
        className="flex flex-wrap items-center gap-4 rounded-2xl border bg-card p-5 shadow-soft"
      >
        <span className="grid size-11 place-items-center rounded-xl bg-secondary text-secondary-foreground">
          <Fingerprint aria-hidden="true" className="size-5" />
        </span>
        <div className="mr-auto min-w-0">
          <h2 id="verify-heading" className="font-semibold">
            Tamper check
          </h2>
          <p className="text-sm text-muted-foreground">
            Recomputes every hash from the first event and reports the first break.
          </p>
        </div>
        <Button
          onClick={() => {
            check.mutate()
          }}
          disabled={check.isPending}
        >
          <ShieldCheck aria-hidden="true" />
          {check.isPending ? 'Verifying…' : 'Verify chain'}
        </Button>
        <div className="w-full" aria-live="polite">
          {check.isSuccess && <CheckResult check={check.data} />}
          {check.isError &&
            (isMissingEndpoint(check.error) ? (
              <p
                role="alert"
                className="mt-1 rounded-xl border border-dashed p-4 text-sm text-muted-foreground"
              >
                The tamper check is not available on this server yet (GET /api/audit/check → 404).
              </p>
            ) : (
              <ErrorMessage error={check.error} />
            ))}
        </div>
      </section>

      <form
        onSubmit={(event) => {
          event.preventDefault()
          go({ action: filter.trim().toUpperCase(), page: 0 })
        }}
        className="flex flex-wrap items-center gap-2"
      >
        <div className="relative w-full sm:w-72">
          <Search
            aria-hidden="true"
            className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
          />
          <label htmlFor="audit-action" className="sr-only">
            Filter by action
          </label>
          <input
            id="audit-action"
            value={filter}
            placeholder="Action, e.g. ITEM_APPROVED"
            onChange={(event) => {
              setFilter(event.target.value)
            }}
            className="h-9 w-full rounded-full border bg-card pr-3 pl-9 font-mono text-sm uppercase outline-none placeholder:font-sans placeholder:normal-case focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/30"
          />
        </div>
        <Button type="submit" variant="outline" size="sm">
          Filter
        </Button>
        {action && (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            onClick={() => {
              setFilter('')
              go({ action: '', page: 0 })
            }}
          >
            Clear
          </Button>
        )}
      </form>

      {audit.isPending && <TableSkeleton label="Loading audit log" />}
      {audit.isError &&
        (isMissingEndpoint(audit.error) ? (
          <FeatureUnavailable
            feature="The audit log"
            endpoint="GET /api/audit"
            requestId={requestIdOf(audit.error)}
          />
        ) : (
          <ErrorMessage error={audit.error} onRetry={() => void audit.refetch()} />
        ))}
      {audit.isSuccess &&
        (audit.data.events.length === 0 ? (
          <EmptyState icon={ScrollText} title="No events match">
            {action ? `Nothing was recorded with the action ${action}.` : 'The log is empty.'}
          </EmptyState>
        ) : (
          <>
            <div className="overflow-x-auto rounded-2xl border bg-card shadow-soft">
              <table className="w-full min-w-[52rem] text-sm">
                <caption className="sr-only">Audit events, newest first</caption>
                <thead className="border-b bg-muted/50">
                  <tr>
                    <th scope="col" className={HEAD}>
                      #
                    </th>
                    <th scope="col" className={HEAD}>
                      When
                    </th>
                    <th scope="col" className={HEAD}>
                      Who
                    </th>
                    <th scope="col" className={HEAD}>
                      Action
                    </th>
                    <th scope="col" className={HEAD}>
                      Subject
                    </th>
                    <th scope="col" className={HEAD}>
                      Request
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y">
                  {audit.data.events.map((event) => {
                    const broken =
                      check.data && !check.data.intact && event.sequence >= check.data.firstBreakAt
                    return (
                      <tr
                        key={event.sequence}
                        className={cn(
                          'transition-colors hover:bg-muted/40',
                          broken && 'bg-red-50/70 dark:bg-red-400/5',
                        )}
                      >
                        <td className="px-4 py-3 font-mono text-xs tabular-nums">
                          {event.sequence}
                          {broken && event.sequence === check.data.firstBreakAt && (
                            <span className="ml-2 rounded bg-red-100 px-1.5 py-px font-sans text-[10px] font-medium text-red-800 dark:bg-red-400/15 dark:text-red-300">
                              first break
                            </span>
                          )}
                        </td>
                        <td className="px-4 py-3 whitespace-nowrap text-muted-foreground">
                          {formatDateTime(event.occurredAt)}
                        </td>
                        <td className="px-4 py-3">{event.actorName ?? event.actor}</td>
                        <td className="px-4 py-3">
                          <span className="rounded-md bg-secondary px-2 py-0.5 font-mono text-xs text-secondary-foreground">
                            {event.action}
                          </span>
                        </td>
                        <td className="max-w-56 truncate px-4 py-3 font-mono text-xs text-muted-foreground">
                          {event.subject}
                        </td>
                        <td className="px-4 py-3 font-mono text-xs text-muted-foreground">
                          {event.requestId || 'worker'}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
            <nav aria-label="Audit pages" className="flex items-center justify-between text-sm">
              <p className="text-muted-foreground">
                {total === 1 ? '1 event' : `${total} events`} · page {page + 1} of {lastPage + 1}
              </p>
              <div className="flex gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  disabled={page === 0}
                  onClick={() => {
                    go({ page: page - 1 })
                  }}
                >
                  <ChevronLeft aria-hidden="true" />
                  Newer
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={page >= lastPage}
                  onClick={() => {
                    go({ page: page + 1 })
                  }}
                >
                  Older
                  <ChevronRight aria-hidden="true" />
                </Button>
              </div>
            </nav>
          </>
        ))}
    </div>
  )
}

function CheckResult({ check }: { readonly check: ChainCheck }) {
  const { intact, title, text } = describeChainCheck(check)
  const Icon = intact ? ShieldCheck : ShieldX
  return (
    <div
      role={intact ? 'status' : 'alert'}
      className={cn(
        'mt-1 flex gap-3 rounded-xl border p-4',
        intact
          ? 'border-emerald-200 bg-emerald-50 text-emerald-900 dark:border-emerald-400/30 dark:bg-emerald-400/10 dark:text-emerald-200'
          : 'border-red-200 bg-red-50 text-red-900 dark:border-red-400/30 dark:bg-red-400/10 dark:text-red-200',
      )}
    >
      <Icon aria-hidden="true" className="mt-0.5 size-5 shrink-0" />
      <div>
        <p className="font-semibold">{title}</p>
        <p className="text-sm">{text}</p>
      </div>
    </div>
  )
}
