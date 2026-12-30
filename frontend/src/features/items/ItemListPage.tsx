import { ChevronLeft, ChevronRight, Library, Plus, Search } from 'lucide-react'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'

import { hasRole, useViewer } from '@/app/auth/viewer'
import { EmptyState } from '@/components/EmptyState'
import { ErrorMessage } from '@/components/ErrorMessage'
import { PageHeader } from '@/components/PageHeader'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Button } from '@/components/ui/button'
import { ROLES } from '@/lib/access'
import { cn } from '@/lib/utils'

import { ITEM_STATUSES, ITEMS_PAGE_SIZE, useItems, type ItemStatus, type ItemSummary } from './api'
import { ItemTable } from './ItemTable'
import { STATUS_LABELS } from './lifecycle'

function parseStatus(value: string | null): ItemStatus | undefined {
  return ITEM_STATUSES.find((status) => status === value)
}

function matches(item: ItemSummary, words: string): boolean {
  const text = `${item.title} ${item.typeName} ${item.ownerName}`.toLowerCase()
  return words
    .toLowerCase()
    .split(/\s+/)
    .filter(Boolean)
    .every((word) => text.includes(word))
}

export function ItemListPage() {
  const viewer = useViewer()
  const [params, setParams] = useSearchParams()
  const status = parseStatus(params.get('status'))
  const page = Math.max(0, Number(params.get('page') ?? '0') || 0)
  const items = useItems(status, page)
  const [search, setSearch] = useState('')

  const go = (next: { status: ItemStatus | undefined; page: number }) => {
    const query: Record<string, string> = {}
    if (next.status) query.status = next.status
    if (next.page > 0) query.page = String(next.page)
    setParams(query, { replace: true })
  }
  const changeStatus = (value: ItemStatus | undefined) => {
    go({ status: value, page: 0 })
  }
  const lastPage = Math.max(0, Math.ceil((items.data?.total ?? 0) / ITEMS_PAGE_SIZE) - 1)

  const shown = items.data?.items.filter((item) => matches(item, search)) ?? []
  const chips: readonly (ItemStatus | undefined)[] = [undefined, ...ITEM_STATUSES]

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Knowledge"
        title="Knowledge items"
        description="Policies, manuals and runbooks, with their review state."
        actions={
          hasRole(viewer, ROLES.author) && (
            <Button asChild>
              <Link to="/items/new">
                <Plus aria-hidden="true" />
                New item
              </Link>
            </Button>
          )
        }
      />

      <div className="flex flex-wrap items-center gap-3">
        <div role="group" aria-label="Status" className="flex flex-wrap gap-1.5">
          {chips.map((value) => {
            const active = value === status
            return (
              <button
                key={value ?? 'ALL'}
                type="button"
                aria-pressed={active}
                onClick={() => {
                  changeStatus(value)
                }}
                className={cn(
                  'rounded-full px-3 py-1.5 text-sm transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring',
                  active
                    ? 'bg-primary text-primary-foreground shadow-soft'
                    : 'bg-card text-muted-foreground ring-1 ring-border hover:text-foreground',
                )}
              >
                {value ? STATUS_LABELS[value] : 'All'}
              </button>
            )
          })}
        </div>
        <div className="relative ml-auto w-full sm:w-64">
          <Search
            aria-hidden="true"
            className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
          />
          <label htmlFor="item-search" className="sr-only">
            Search items on this page
          </label>
          <input
            id="item-search"
            type="search"
            value={search}
            placeholder="Search by title, type or owner"
            onChange={(event) => {
              setSearch(event.target.value)
            }}
            className="h-9 w-full rounded-full border bg-card pr-3 pl-9 text-sm outline-none focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/30"
          />
        </div>
      </div>

      {items.isPending && <TableSkeleton label="Loading items" />}
      {items.isError && <ErrorMessage error={items.error} onRetry={() => void items.refetch()} />}
      {items.isSuccess &&
        (shown.length === 0 ? (
          <EmptyState icon={Library} title="No items match this filter.">
            Try another status{search ? ' or clear the search' : ''}.
          </EmptyState>
        ) : (
          <>
            <ItemTable items={shown} caption="Knowledge items" />
            <nav aria-label="Item pages" className="flex flex-wrap items-center gap-3 text-sm">
              <p className="mr-auto text-muted-foreground">
                Showing {shown.length} of {items.data.total}
                {lastPage > 0 && ` · page ${String(page + 1)} of ${String(lastPage + 1)}`}
              </p>
              {lastPage > 0 && (
                <>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={page === 0}
                    onClick={() => {
                      go({ status, page: page - 1 })
                    }}
                  >
                    <ChevronLeft aria-hidden="true" />
                    Previous
                  </Button>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={page >= lastPage}
                    onClick={() => {
                      go({ status, page: page + 1 })
                    }}
                  >
                    Next
                    <ChevronRight aria-hidden="true" />
                  </Button>
                </>
              )}
            </nav>
          </>
        ))}
    </div>
  )
}
