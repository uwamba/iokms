import {
  CircleStop,
  Eye,
  Quote,
  SearchX,
  SendHorizontal,
  ShieldCheck,
  TriangleAlert,
  type LucideIcon,
} from 'lucide-react'
import { useEffect, useId, useState, type KeyboardEvent, type SyntheticEvent } from 'react'
import { useSearchParams } from 'react-router'

import { EmptyState } from '@/components/EmptyState'
import { ErrorMessage } from '@/components/ErrorMessage'
import { LogoMark } from '@/components/Logo'
import { PageHeader } from '@/components/PageHeader'
import { Button } from '@/components/ui/button'
import { plural } from '@/lib/format'
import { cn } from '@/lib/utils'

import { AnswerText } from './AnswerText'
import { isAsking, type AskState } from './askState'
import { SourceCard } from './SourceCard'
import { useAsk } from './useAsk'

export const MAX_QUESTION_LENGTH = 2000

/** One short sentence for screen readers per phase, never per word. */
function progressMessage(state: AskState): string {
  switch (state.phase) {
    case 'idle':
      return ''
    case 'waiting':
      return 'Searching the passages you may see…'
    case 'answering':
      return state.sources?.length
        ? `Found ${plural(state.sources.length, 'source')}. Writing the answer…`
        : 'Checking…'
    case 'done':
      return state.sources?.length ? 'Answer complete.' : 'No matching passages were found.'
    case 'stopped':
      return 'Stopped.'
    case 'error':
      return 'The answer failed.'
  }
}

const PRINCIPLES: readonly { icon: LucideIcon; title: string; text: string }[] = [
  {
    icon: Eye,
    title: 'Only what you may see',
    text: 'Access rules run before the search, so hidden content never reaches the answer.',
  },
  {
    icon: Quote,
    title: 'Every claim cited',
    text: 'Each answer links to the passages it uses; invented citations are removed.',
  },
  {
    icon: ShieldCheck,
    title: 'Trust you can read',
    text: 'Sources show how fresh, verified and complete they are, and why.',
  },
]

export function AskPage() {
  const questionId = useId()
  const { state, ask, stop } = useAsk()
  const [params, setParams] = useSearchParams()
  const [question, setQuestion] = useState(() => params.get('q') ?? '')
  const busy = isAsking(state)
  const trimmed = question.trim()

  // A question handed over from Home (/ask?q=…) is asked, then removed from the address.
  // No "asked already" flag: under StrictMode the first request is cancelled by the
  // unmount check of useAsk, and the second run must ask again (a new question cancels
  // the previous one, so asking twice is safe).
  useEffect(() => {
    const fromLink = params.get('q')?.trim()
    if (!fromLink) return
    ask(fromLink)
    setParams({}, { replace: true })
  }, [ask, params, setParams])

  const submit = (event?: SyntheticEvent) => {
    event?.preventDefault()
    if (trimmed && !busy) ask(trimmed)
  }

  const onKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault()
      submit()
    }
  }

  const sources = state.sources ?? []
  const nothingFound = state.sources !== null && sources.length === 0
  const done = state.done

  return (
    <div className="max-w-4xl space-y-8">
      <PageHeader
        eyebrow="Assistant"
        title="Ask"
        description="Ask in your own words. Answers come only from knowledge you may see, and cite it."
      />

      <form
        onSubmit={submit}
        className="rounded-2xl border bg-card shadow-soft transition focus-within:border-brand/60 focus-within:ring-4 focus-within:ring-brand/15"
      >
        <label htmlFor={questionId} className="block px-5 pt-4 text-sm font-medium">
          Your question
        </label>
        <textarea
          id={questionId}
          rows={3}
          maxLength={MAX_QUESTION_LENGTH}
          value={question}
          placeholder="e.g. How many days of annual leave do staff get?"
          aria-describedby={`${questionId}-hint`}
          onChange={(event) => {
            setQuestion(event.target.value)
          }}
          onKeyDown={onKeyDown}
          className="block w-full resize-none bg-transparent px-5 py-2 text-base outline-none placeholder:text-muted-foreground/70"
        />
        <div className="flex flex-wrap items-center gap-3 border-t px-5 py-3">
          <p id={`${questionId}-hint`} className="mr-auto text-xs text-muted-foreground">
            Answers come only from documents you may see, and cite them. Enter sends, Shift+Enter
            adds a line.
          </p>
          {busy && (
            <Button type="button" variant="outline" onClick={stop}>
              <CircleStop aria-hidden="true" />
              Stop
            </Button>
          )}
          <Button type="submit" disabled={!trimmed || busy}>
            <SendHorizontal aria-hidden="true" />
            Ask
          </Button>
        </div>
      </form>

      <p role="status" className="sr-only">
        {progressMessage(state)}
      </p>

      {state.phase === 'idle' && (
        <ul className="grid gap-4 sm:grid-cols-3">
          {PRINCIPLES.map(({ icon: Icon, title, text }) => (
            <li key={title} className="rounded-2xl border bg-card/60 p-5">
              <Icon aria-hidden="true" className="mb-3 size-5 text-brand" />
              <p className="font-medium">{title}</p>
              <p className="mt-1 text-sm text-muted-foreground">{text}</p>
            </li>
          ))}
        </ul>
      )}

      {state.phase === 'waiting' && (
        <div className="flex items-center gap-3 text-sm text-muted-foreground" aria-hidden="true">
          <LogoMark className="size-6 animate-pulse" />
          Searching the passages you may see…
        </div>
      )}

      {state.phase === 'error' && (
        <ErrorMessage
          error={state.error}
          onRetry={() => {
            ask(state.question)
          }}
        />
      )}

      {nothingFound && (
        <EmptyState icon={SearchX} title="No matching knowledge">
          No passage you may see matches this question, so no answer was written. Try other words,
          or ask the owner of the knowledge to publish it.
        </EmptyState>
      )}

      {sources.length > 0 && (
        <article
          aria-labelledby={`${questionId}-answer`}
          aria-busy={busy}
          className="space-y-4 rounded-2xl border bg-card p-6 shadow-soft"
        >
          <div className="flex items-center gap-3">
            <LogoMark className="size-8" />
            <h2 id={`${questionId}-answer`} className="font-display text-xl font-semibold">
              Answer
            </h2>
            <AnswerPill state={state} />
          </div>
          {state.answer ? (
            <div className="text-[15px]">
              <AnswerText text={state.answer} sources={sources} done={done} />
            </div>
          ) : (
            busy && (
              <p className="flex items-center gap-2 text-sm text-muted-foreground">
                <TypingDots />
                Writing…
              </p>
            )
          )}
          {state.phase === 'stopped' && (
            <p className="text-sm text-muted-foreground">You stopped the answer here.</p>
          )}
          {done && done.removedCitations > 0 && (
            <p className="text-sm text-muted-foreground">
              {done.removedCitations === 1
                ? '1 citation was removed because it pointed to no source.'
                : `${done.removedCitations} citations were removed because they pointed to no source.`}
            </p>
          )}
          {done && done.warnings.length > 0 && (
            <ul
              aria-label="Warnings"
              className="space-y-1 rounded-xl border border-amber-300 bg-amber-50 p-3 text-sm text-amber-900 dark:border-amber-400/30 dark:bg-amber-400/10 dark:text-amber-200"
            >
              {done.warnings.map((warning) => (
                <li key={warning} className="flex gap-2">
                  <TriangleAlert aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
                  {warning}
                </li>
              ))}
            </ul>
          )}
        </article>
      )}

      {sources.length > 0 && (
        <section aria-labelledby={`${questionId}-sources`} className="space-y-3">
          <h2
            id={`${questionId}-sources`}
            className="text-sm font-medium tracking-wider text-muted-foreground uppercase"
          >
            Sources
          </h2>
          <ol className="grid gap-4">
            {sources.map((passage, index) => (
              <SourceCard
                key={passage.id}
                number={index + 1}
                passage={passage}
                cited={done ? done.citations.includes(passage.id) : undefined}
              />
            ))}
          </ol>
        </section>
      )}
    </div>
  )
}

function AnswerPill({ state }: { readonly state: AskState }) {
  const look: Partial<Record<AskState['phase'], [string, string]>> = {
    answering: ['Writing', 'bg-brand/15 text-teal-800 dark:text-teal-200'],
    done: [
      'Complete',
      'bg-emerald-100 text-emerald-800 dark:bg-emerald-400/15 dark:text-emerald-300',
    ],
    stopped: ['Stopped', 'bg-muted text-muted-foreground'],
    error: ['Failed', 'bg-red-100 text-red-800 dark:bg-red-400/15 dark:text-red-300'],
  }
  const entry = look[state.phase]
  if (!entry) return null
  return (
    <span
      aria-hidden="true"
      className={cn('rounded-full px-2.5 py-0.5 text-xs font-medium', entry[1])}
    >
      {entry[0]}
    </span>
  )
}

function TypingDots() {
  return (
    <span aria-hidden="true" className="flex gap-1">
      {[0, 150, 300].map((delay) => (
        <span
          key={delay}
          className="size-1.5 animate-bounce rounded-full bg-brand"
          style={{ animationDelay: `${delay}ms` }}
        />
      ))}
    </span>
  )
}
