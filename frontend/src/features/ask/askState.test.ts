import { describe, expect, it } from 'vitest'

import type { Passage } from './api'
import { askReducer, initialAskState, isAsking, type AskAction, type AskState } from './askState'

const passage = { id: 'p1' } as Passage
const done = { citations: ['p1'], removedCitations: 0, warnings: [] }

const run = (...actions: AskAction[]): AskState => actions.reduce(askReducer, initialAskState)

describe('askReducer', () => {
  it('goes idle → waiting → answering → done, building the answer from tokens', () => {
    const state = run(
      { type: 'start', question: 'Q' },
      { type: 'sources', passages: [passage] },
      { type: 'token', text: 'Hello ' },
      { type: 'token', text: 'world' },
      { type: 'done', payload: done },
    )
    expect(state).toMatchObject({
      phase: 'done',
      question: 'Q',
      sources: [passage],
      answer: 'Hello world',
      done,
    })
  })

  it('ignores tokens before the sources event and events after the end', () => {
    expect(run({ type: 'start', question: 'Q' }, { type: 'token', text: 'early' }).answer).toBe('')
    const finished = run(
      { type: 'start', question: 'Q' },
      { type: 'sources', passages: [] },
      { type: 'done', payload: done },
    )
    expect(askReducer(finished, { type: 'token', text: 'late' })).toBe(finished)
    expect(askReducer(finished, { type: 'fail', error: 'x' })).toBe(finished)
    expect(askReducer(finished, { type: 'sources', passages: [passage] })).toBe(finished)
  })

  it('stops or fails only while running', () => {
    expect(run({ type: 'start', question: 'Q' }, { type: 'stop' }).phase).toBe('stopped')
    expect(run({ type: 'start', question: 'Q' }, { type: 'fail', error: 'boom' })).toMatchObject({
      phase: 'error',
      error: 'boom',
    })
    expect(run({ type: 'stop' })).toBe(initialAskState)
    expect(run({ type: 'done', payload: done })).toBe(initialAskState)
  })

  it('starts each question from scratch, and reset clears everything', () => {
    const first = run(
      { type: 'start', question: 'A' },
      { type: 'sources', passages: [passage] },
      { type: 'token', text: 'x' },
    )
    expect(askReducer(first, { type: 'start', question: 'B' })).toMatchObject({
      question: 'B',
      sources: null,
      answer: '',
    })
    expect(askReducer(first, { type: 'reset' })).toBe(initialAskState)
  })

  it('reports whether a question is running', () => {
    expect(isAsking(run({ type: 'start', question: 'Q' }))).toBe(true)
    expect(isAsking(initialAskState)).toBe(false)
  })
})
