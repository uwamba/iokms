import {
  ArrowRight,
  ClipboardCheck,
  FilePen,
  Library,
  SendHorizontal,
  Sparkles,
  type LucideIcon,
} from 'lucide-react'
import { useState } from 'react'
import { useAuth } from 'react-oidc-context'
import { Link, useNavigate } from 'react-router'

import { Skeleton } from '@/components/ui/skeleton'
import { useItems, type ItemSummary } from '@/features/items/api'
import { StatusBadge } from '@/features/items/StatusBadge'
import { ROLES } from '@/lib/access'
import { formatDateTime, greetingFor } from '@/lib/format'

import { displayNameOf } from './auth/oidc'
import { hasRole, useViewer } from './auth/viewer'

const SUGGESTIONS = [
  'How many days of annual leave do staff get?',
  'What do we do when the VPN is down?',
]

export function HomePage() {
  const auth = useAuth()
  const viewer = useViewer()
  const navigate = useNavigate()
  // Recent items, plus one page per status for the figures (their totals come from the server).
  const items = useItems(undefined)
  const drafts = useItems('DRAFT')
  const reviewing = useItems('IN_REVIEW')
  const published = useItems('PUBLISHED')
  const due = useItems('DUE_FOR_REVIEW')
  const [question, setQuestion] = useState('')
  const firstName = displayNameOf(auth.user?.profile).split(' ')[0] ?? ''

  const ask = (text: string) => {
    const trimmed = text.trim()
    if (trimmed) void navigate(`/ask?q=${encodeURIComponent(trimmed)}`)
  }

  const all = items.data?.items ?? []
  const myDrafts = drafts.data?.items.filter((item) => item.ownerId === viewer.userId).length
  const inReview = reviewing.data?.total
  const live = published.data && due.data ? published.data.total + due.data.total : undefined
  const isReviewer = hasRole(viewer, ROLES.reviewer)

  return (
    <div className="space-y-8">
      <section className="relative overflow-hidden rounded-3xl bg-sidebar px-6 py-10 text-white shadow-lift ring-1 ring-white/5 sm:px-10 sm:py-12 dark:ring-white/10">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 -right-16 size-72 rounded-full bg-teal-400/25 blur-3xl"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -bottom-32 left-1/3 size-80 rounded-full bg-indigo-500/30 blur-3xl"
        />
        <div className="relative max-w-2xl space-y-6">
          <div className="space-y-2">
            <p className="flex items-center gap-2 text-sm text-teal-200">
              <Sparkles aria-hidden="true" className="size-4" />
              Answers from your organisation&apos;s own documents
            </p>
            <h1 className="font-display text-4xl font-semibold tracking-tight sm:text-5xl">
              {greetingFor(new Date().getHours())}, {firstName}
            </h1>
            <p className="text-indigo-100/80">
              Ask a question in your own words. Every answer cites the knowledge it comes from.
            </p>
          </div>
          <form
            onSubmit={(event) => {
              event.preventDefault()
              ask(question)
            }}
            className="flex items-center gap-2 rounded-2xl bg-white p-2 shadow-xl ring-1 ring-white/20 focus-within:ring-4 focus-within:ring-teal-300/40"
          >
            <label htmlFor="home-question" className="sr-only">
              Ask a question
            </label>
            <input
              id="home-question"
              value={question}
              onChange={(event) => {
                setQuestion(event.target.value)
              }}
              placeholder="Ask anything, e.g. how many leave days do I get?"
              className="min-w-0 flex-1 bg-transparent px-3 py-2 text-base text-slate-900 outline-none placeholder:text-slate-400"
            />
            <button
              type="submit"
              disabled={!question.trim()}
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-indigo-500 disabled:opacity-50"
            >
              <SendHorizontal aria-hidden="true" className="size-4" />
              Ask
            </button>
          </form>
          <div className="flex flex-wrap gap-2">
            {SUGGESTIONS.map((suggestion) => (
              <button
                key={suggestion}
                type="button"
                onClick={() => {
                  ask(suggestion)
                }}
                className="rounded-full bg-white/10 px-3 py-1 text-xs text-indigo-50 ring-1 ring-white/15 transition hover:bg-white/20"
              >
                {suggestion}
              </button>
            ))}
          </div>
        </div>
      </section>

      <section aria-label="At a glance" className="grid gap-4 sm:grid-cols-3">
        <StatTile
          icon={FilePen}
          label="My drafts"
          value={myDrafts}
          to="/items?status=DRAFT"
          tone="bg-slate-100 text-slate-700 dark:bg-slate-500/15 dark:text-slate-300"
        />
        <StatTile
          icon={ClipboardCheck}
          label="Waiting for review"
          value={inReview}
          to={isReviewer ? '/reviews' : '/items?status=IN_REVIEW'}
          tone="bg-amber-100 text-amber-800 dark:bg-amber-400/15 dark:text-amber-300"
        />
        <StatTile
          icon={Library}
          label="Published"
          value={live}
          to="/items?status=PUBLISHED"
          tone="bg-emerald-100 text-emerald-800 dark:bg-emerald-400/15 dark:text-emerald-300"
        />
      </section>

      <section aria-labelledby="recent-heading" className="rounded-2xl border bg-card shadow-soft">
        <div className="flex items-center justify-between border-b px-5 py-4">
          <h2 id="recent-heading" className="font-semibold">
            Recently updated
          </h2>
          <Link
            to="/items"
            className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline"
          >
            All items <ArrowRight aria-hidden="true" className="size-4" />
          </Link>
        </div>
        {items.isPending ? (
          <div className="space-y-3 p-5">
            {[0, 1, 2].map((row) => (
              <Skeleton key={row} className="h-10 w-full" />
            ))}
          </div>
        ) : (
          <ul className="divide-y">
            {all.slice(0, 5).map((item) => (
              <RecentRow key={item.id} item={item} />
            ))}
            {all.length === 0 && (
              <li className="px-5 py-8 text-center text-sm text-muted-foreground">
                No knowledge items yet.
              </li>
            )}
          </ul>
        )}
      </section>
    </div>
  )
}

interface StatTileProps {
  readonly icon: LucideIcon
  readonly label: string
  readonly value: number | undefined
  readonly to: string
  readonly tone: string
}

function StatTile({ icon: Icon, label, value, to, tone }: StatTileProps) {
  return (
    <Link
      to={to}
      className="group flex items-center gap-4 rounded-2xl border bg-card p-5 shadow-soft transition hover:-translate-y-0.5 hover:shadow-lift focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
    >
      <span className={`grid size-11 place-items-center rounded-xl ${tone}`}>
        <Icon aria-hidden="true" className="size-5" />
      </span>
      <span className="min-w-0">
        <span className="block font-display text-3xl leading-none font-semibold tabular-nums">
          {value ?? '–'}
        </span>
        <span className="mt-1 block text-sm text-muted-foreground">{label}</span>
      </span>
      <ArrowRight
        aria-hidden="true"
        className="ml-auto size-4 text-muted-foreground opacity-0 transition group-hover:opacity-100"
      />
    </Link>
  )
}

function RecentRow({ item }: { readonly item: ItemSummary }) {
  return (
    <li>
      <Link
        to={`/items/${item.id}`}
        className="flex flex-wrap items-center gap-x-4 gap-y-1 px-5 py-3.5 transition-colors hover:bg-muted/60"
      >
        <span className="min-w-0 flex-1">
          <span className="block truncate font-medium">{item.title}</span>
          <span className="block text-xs text-muted-foreground">
            {item.typeName} · {item.ownerName}
          </span>
        </span>
        <StatusBadge status={item.status} />
        <span className="w-36 text-right text-xs text-muted-foreground">
          {formatDateTime(item.updatedAt)}
        </span>
      </Link>
    </li>
  )
}
