import { ApiError, apiErrorBodySchema } from '@/api/ApiError'

import { doneEventSchema, sourcesEventSchema, tokenEventSchema } from './api'
import type { AskAction } from './askState'
import { readSse, type SseEvent } from './sse'

export interface AskRequest {
  readonly baseUrl: string
  readonly token: string | undefined
  readonly question: string
  readonly signal: AbortSignal
}

const protocolError = (message: string) => new ApiError(502, { code: 'BAD_STREAM', message })

/** Turns one server-sent event into a state action; every payload is checked first. */
export function actionFor(event: SseEvent): AskAction | 'ignore' {
  const json: unknown = (() => {
    try {
      return JSON.parse(event.data) as unknown
    } catch {
      return undefined
    }
  })()

  switch (event.event) {
    case 'sources': {
      const parsed = sourcesEventSchema.safeParse(json)
      return parsed.success
        ? { type: 'sources', passages: parsed.data.passages }
        : { type: 'fail', error: protocolError('The sources could not be read.') }
    }
    case 'token': {
      const parsed = tokenEventSchema.safeParse(json)
      return parsed.success
        ? { type: 'token', text: parsed.data.text }
        : { type: 'fail', error: protocolError('Part of the answer could not be read.') }
    }
    case 'done': {
      const parsed = doneEventSchema.safeParse(json)
      return parsed.success
        ? { type: 'done', payload: parsed.data }
        : { type: 'fail', error: protocolError('The end of the answer could not be read.') }
    }
    case 'error': {
      const parsed = apiErrorBodySchema.safeParse(json)
      return {
        type: 'fail',
        error: parsed.success
          ? new ApiError(503, parsed.data)
          : protocolError('The answer failed on the server.'),
      }
    }
    default:
      return 'ignore' // unknown events are allowed by the SSE format
  }
}

/** POST /api/ask and dispatch the events as they arrive (spec D6 §2). */
export async function askStream(
  request: AskRequest,
  dispatch: (action: AskAction) => void,
): Promise<void> {
  const headers = new Headers({
    Accept: 'text/event-stream',
    'Content-Type': 'application/json',
  })
  if (request.token) headers.set('Authorization', `Bearer ${request.token}`)

  // An object, not a let: it is changed inside callbacks, which narrowing cannot see.
  const stream = { finished: false }
  const send = (action: AskAction) => {
    if (stream.finished) return
    if (action.type === 'done' || action.type === 'fail') stream.finished = true
    dispatch(action)
  }

  try {
    const response = await fetch(new URL(`${request.baseUrl}/ask`, window.location.origin), {
      method: 'POST',
      headers,
      body: JSON.stringify({ question: request.question }),
      signal: request.signal,
    })
    if (!response.ok) {
      send({ type: 'fail', error: await ApiError.fromResponse(response) })
      return
    }
    await readSse(response.body ?? new ReadableStream(), (event) => {
      const action = actionFor(event)
      if (action !== 'ignore') send(action)
    })
    if (!stream.finished) {
      send({ type: 'fail', error: protocolError('The answer stopped before it was complete.') })
    }
  } catch (error) {
    if (request.signal.aborted) return // the user stopped it; the reducer already knows
    send({ type: 'fail', error: ApiError.network(error) })
  }
}
