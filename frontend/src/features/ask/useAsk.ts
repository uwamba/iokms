import { useCallback, useEffect, useReducer, useRef } from 'react'
import { useAuth } from 'react-oidc-context'

import { useConfig } from '@/app/config'

import { askReducer, initialAskState, type AskState } from './askState'
import { askStream } from './askStream'

export interface UseAsk {
  readonly state: AskState
  readonly ask: (question: string) => void
  readonly stop: () => void
  readonly reset: () => void
}

/** One question at a time; a new question, Stop or leaving the page ends the stream. */
export function useAsk(): UseAsk {
  const { apiBaseUrl } = useConfig()
  const token = useAuth().user?.access_token
  const [state, dispatch] = useReducer(askReducer, initialAskState)
  const controller = useRef<AbortController | null>(null)

  const abort = useCallback(() => {
    controller.current?.abort()
    controller.current = null
  }, [])

  const ask = useCallback(
    (question: string) => {
      abort()
      const current = new AbortController()
      controller.current = current
      dispatch({ type: 'start', question })
      void askStream({ baseUrl: apiBaseUrl, token, question, signal: current.signal }, (action) => {
        if (!current.signal.aborted) dispatch(action)
      })
    },
    [abort, apiBaseUrl, token],
  )

  const stop = useCallback(() => {
    abort()
    dispatch({ type: 'stop' })
  }, [abort])

  const reset = useCallback(() => {
    abort()
    dispatch({ type: 'reset' })
  }, [abort])

  useEffect(() => abort, [abort])

  return { state, ask, stop, reset }
}
