import type { ReactNode } from 'react'

import type { DoneEvent, Passage } from './api'

const MARKER = /\[(\d+)\]/g

interface AnswerTextProps {
  readonly text: string
  readonly sources: readonly Passage[]
  /** null while streaming; then markers are shown as they come. */
  readonly done: DoneEvent | null
}

/**
 * The answer with each [n] turned into a link to its source card. Once the answer is done,
 * a marker the answer check did not keep (D7 §1) is hidden, so no invented source is shown.
 */
export function AnswerText({ text, sources, done }: AnswerTextProps) {
  const parts: ReactNode[] = []
  let last = 0
  for (const match of text.matchAll(MARKER)) {
    parts.push(text.slice(last, match.index))
    last = match.index + match[0].length
    const number = Number(match[1])
    const passage = sources[number - 1]
    const kept = passage && (!done || done.citations.includes(passage.id))

    if (kept) {
      parts.push(
        <sup key={match.index}>
          <a
            href={`#source-${passage.id}`}
            className="font-mono text-xs text-primary underline-offset-2 hover:underline"
            aria-label={`source ${number}: ${passage.itemTitle}`}
          >
            [{number}]
          </a>
        </sup>,
      )
    } else if (!done) {
      parts.push(
        <sup key={match.index} className="font-mono text-xs text-muted-foreground">
          [{number}]
        </sup>,
      )
    }
  }
  parts.push(text.slice(last))

  return <p className="leading-relaxed whitespace-pre-wrap">{parts}</p>
}
