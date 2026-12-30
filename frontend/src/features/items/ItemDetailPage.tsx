import { ArrowLeft, Check, Eye, Lock, Pencil, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link, useParams } from 'react-router'

import { useViewer } from '@/app/auth/viewer'
import { ErrorMessage } from '@/components/ErrorMessage'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Button } from '@/components/ui/button'
import { UserAvatar } from '@/components/UserAvatar'
import { VISIBILITY_LABELS } from '@/lib/access'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

import { FilesSection } from '../ingestion/FilesSection'
import { useTypes, type KnowledgeType } from '../types/api'
import { useItem, useItemTransition, type ItemDetail, type ItemStatus, type Version } from './api'
import { availableActions } from './lifecycle'
import { StatusBadge } from './StatusBadge'
import { TransitionButtons } from './TransitionButtons'

export function ItemDetailPage() {
  const { id = '' } = useParams()
  const item = useItem(id)
  const types = useTypes()

  if (item.isPending) return <TableSkeleton label="Loading item" />
  if (item.isError) return <ErrorMessage error={item.error} onRetry={() => void item.refetch()} />

  const type = types.data?.find((candidate) => candidate.id === item.data.typeId)
  return <ItemView item={item.data} type={type} />
}

function ItemView({
  item,
  type,
}: {
  readonly item: ItemDetail
  readonly type: KnowledgeType | undefined
}) {
  const viewer = useViewer()
  const transition = useItemTransition()
  const actions = availableActions(item, viewer)

  return (
    <article className="space-y-8">
      <header className="space-y-4">
        <Link
          to="/items"
          className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          All items
        </Link>
        <div className="flex flex-wrap items-start gap-4">
          <div className="mr-auto min-w-0 space-y-2">
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="font-display text-3xl font-semibold tracking-tight">{item.title}</h1>
              <StatusBadge status={item.status} />
            </div>
            <p className="text-sm text-muted-foreground">
              {item.typeName} · owned by {item.ownerName} · updated {formatDateTime(item.updatedAt)}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            {actions.includes('edit') && (
              <Button asChild variant="outline">
                <Link to={`/items/${item.id}/edit`}>
                  <Pencil aria-hidden="true" />
                  {item.status === 'PUBLISHED' ? 'Edit (new version)' : 'Edit draft'}
                </Link>
              </Button>
            )}
            <TransitionButtons
              actions={actions}
              pending={transition.isPending}
              onTransition={(action) => {
                transition.mutate({ id: item.id, action })
              }}
            />
          </div>
        </div>
        {transition.isError && <ErrorMessage error={transition.error} />}
      </header>

      <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_18rem]">
        <div className="min-w-0 space-y-6">
          {item.draft && (
            <VersionCard
              title={`Draft · version ${item.draft.number}`}
              tag="Work in progress"
              version={item.draft}
              type={type}
            />
          )}
          {item.published && (
            <VersionCard
              title={`Published · version ${item.published.number}`}
              tag="Live for readers"
              live
              version={item.published}
              type={type}
            />
          )}
          <FilesSection itemId={item.id} status={item.status} />
        </div>

        <aside className="space-y-4">
          <SidePanel title="Lifecycle">
            <LifecycleTrack status={item.status} />
          </SidePanel>
          <SidePanel title="Who may see it">
            <p className="flex items-center gap-2 text-sm">
              <Eye aria-hidden="true" className="size-4 text-muted-foreground" />
              {VISIBILITY_LABELS[item.policy.visibility]}
            </p>
            <p className="flex items-center gap-2 text-sm">
              <Lock aria-hidden="true" className="size-4 text-muted-foreground" />
              <span className="rounded-md bg-secondary px-2 py-0.5 font-mono text-xs text-secondary-foreground">
                {item.policy.classification}
              </span>
            </p>
            {item.policy.allowedGroups.length > 0 && (
              <div className="flex flex-wrap items-center gap-1.5">
                <Users aria-hidden="true" className="size-4 text-muted-foreground" />
                {item.policy.allowedGroups.map((group) => (
                  <span key={group} className="rounded-full bg-muted px-2 py-0.5 text-xs">
                    {group}
                  </span>
                ))}
              </div>
            )}
          </SidePanel>
          <SidePanel title="Owner">
            <p className="flex items-center gap-3 text-sm">
              <UserAvatar name={item.ownerName} className="size-8 text-xs" />
              <span>
                <span className="block font-medium">{item.ownerName}</span>
                <span className="block text-xs text-muted-foreground">{item.typeName}</span>
              </span>
            </p>
          </SidePanel>
        </aside>
      </div>
    </article>
  )
}

function SidePanel({ title, children }: { readonly title: string; readonly children: ReactNode }) {
  return (
    <section className="space-y-3 rounded-2xl border bg-card p-5 shadow-soft">
      <h2 className="text-xs font-medium tracking-wider text-muted-foreground uppercase">
        {title}
      </h2>
      {children}
    </section>
  )
}

/** Write → Review → Publish, with where the item is now (verbs, so they never repeat the badge). */
const TRACK = ['Write', 'Review', 'Publish'] as const
const TRACK_INDEX: Readonly<Record<ItemStatus, number>> = {
  DRAFT: 0,
  IN_REVIEW: 1,
  PUBLISHED: 3,
  DUE_FOR_REVIEW: 3,
  ARCHIVED: 3,
}

function LifecycleTrack({ status }: { readonly status: ItemStatus }) {
  const current = TRACK_INDEX[status]
  return (
    <ol className="flex items-center gap-2" aria-label="Lifecycle steps">
      {TRACK.map((step, index) => {
        const done = index < current
        const now = index === current
        return (
          <li key={step} className="flex flex-1 flex-col items-center gap-1.5 text-xs">
            <span
              className={cn(
                'grid size-7 place-items-center rounded-full text-[11px] font-semibold ring-1',
                done && 'bg-emerald-500 text-white ring-emerald-500',
                now && 'bg-primary text-primary-foreground ring-primary',
                !done && !now && 'bg-muted text-muted-foreground ring-border',
              )}
              aria-hidden="true"
            >
              {done ? <Check className="size-3.5" /> : index + 1}
            </span>
            <span className={cn(now ? 'font-medium' : 'text-muted-foreground')}>
              {step}
              <span className="sr-only">
                {done ? ' (done)' : now ? ' (current step)' : ' (not yet)'}
              </span>
            </span>
          </li>
        )
      })}
    </ol>
  )
}

function VersionCard({
  title,
  tag,
  live = false,
  version,
  type,
}: {
  readonly title: string
  readonly tag: string
  readonly live?: boolean
  readonly version: Version
  readonly type: KnowledgeType | undefined
}) {
  const labelOf = (key: string) => type?.fields.find((field) => field.key === key)?.label ?? key
  const entries = Object.entries(version.fieldValues)

  return (
    <section
      className={cn(
        'overflow-hidden rounded-2xl border bg-card shadow-soft',
        live && 'border-emerald-200 dark:border-emerald-400/25',
      )}
    >
      <div className="flex flex-wrap items-center gap-3 border-b px-6 py-4">
        <h2 className="font-semibold">{title}</h2>
        <span
          className={cn(
            'rounded-full px-2.5 py-0.5 text-xs',
            live
              ? 'bg-emerald-50 text-emerald-800 dark:bg-emerald-400/10 dark:text-emerald-300'
              : 'bg-amber-50 text-amber-800 dark:bg-amber-400/10 dark:text-amber-300',
          )}
        >
          {tag}
        </span>
      </div>
      <div className="space-y-5 p-6">
        {entries.length > 0 && (
          <dl className="grid gap-3 sm:grid-cols-2">
            {entries.map(([key, value]) => (
              <div key={key} className="rounded-xl bg-muted/60 px-4 py-3">
                <dt className="text-xs text-muted-foreground">{labelOf(key)}</dt>
                <dd className="mt-0.5 font-medium break-words">{value}</dd>
              </div>
            ))}
          </dl>
        )}
        {version.content && (
          <p className="leading-relaxed whitespace-pre-wrap text-foreground/90">
            {version.content}
          </p>
        )}
      </div>
    </section>
  )
}
