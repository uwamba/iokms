import type { DoneEvent, Passage } from './api'

/**
 * idle → waiting (question sent) → answering (sources arrived) → done
 * and, from waiting or answering, → stopped (user) or → error.
 */
export type AskPhase = 'idle' | 'waiting' | 'answering' | 'done' | 'stopped' | 'error'

export interface AskState {
  readonly phase: AskPhase
  readonly question: string
  /** null until the sources event; an empty list means nothing matched. */
  readonly sources: readonly Passage[] | null
  readonly answer: string
  readonly done: DoneEvent | null
  readonly error: unknown
}

export type AskAction =
  | { type: 'start'; question: string }
  | { type: 'sources'; passages: Passage[] }
  | { type: 'token'; text: string }
  | { type: 'done'; payload: DoneEvent }
  | { type: 'fail'; error: unknown }
  | { type: 'stop' }
  | { type: 'reset' }

export const initialAskState: AskState = {
  phase: 'idle',
  question: '',
  sources: null,
  answer: '',
  done: null,
  error: null,
}

const isRunning = (phase: AskPhase) => phase === 'waiting' || phase === 'answering'

export function askReducer(state: AskState, action: AskAction): AskState {
  switch (action.type) {
    case 'start':
      return { ...initialAskState, phase: 'waiting', question: action.question }
    case 'reset':
      return initialAskState
    case 'sources':
      return state.phase === 'waiting'
        ? { ...state, phase: 'answering', sources: action.passages }
        : state
    case 'token':
      return state.phase === 'answering' ? { ...state, answer: state.answer + action.text } : state
    case 'done':
      return isRunning(state.phase) ? { ...state, phase: 'done', done: action.payload } : state
    case 'fail':
      return isRunning(state.phase) ? { ...state, phase: 'error', error: action.error } : state
    case 'stop':
      return isRunning(state.phase) ? { ...state, phase: 'stopped' } : state
  }
}

export function isAsking(state: AskState): boolean {
  return isRunning(state.phase)
}
