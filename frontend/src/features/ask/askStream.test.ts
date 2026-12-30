import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { ApiError } from '@/api/ApiError'
import { server } from '@/test/server'

import type { AskAction } from './askState'
import { actionFor, askStream } from './askStream'

async function collect(question: string, signal = new AbortController().signal) {
  const actions: AskAction[] = []
  await askStream({ baseUrl: '/api', token: 'tok', question, signal }, (action) =>
    actions.push(action),
  )
  return actions
}

const streamOf = (text: string) =>
  new HttpResponse(text, { headers: { 'Content-Type': 'text/event-stream' } })

describe('actionFor', () => {
  it('turns valid events into actions', () => {
    expect(actionFor({ event: 'token', data: '{"text":"Hi"}' })).toEqual({
      type: 'token',
      text: 'Hi',
    })
    expect(
      actionFor({ event: 'done', data: '{"citations":[],"removedCitations":0,"warnings":[]}' }),
    ).toMatchObject({ type: 'done' })
  })

  it.each(['sources', 'token', 'done'])('fails on a malformed %s event', (event) => {
    const action = actionFor({ event, data: '{not json' })
    expect(action).toMatchObject({ type: 'fail' })
    expect((action as { error: ApiError }).error.code).toBe('BAD_STREAM')
  })

  it('turns an error event into a 503 ApiError with its request id', () => {
    const action = actionFor({
      event: 'error',
      data: '{"code":"MODEL_UNAVAILABLE","message":"Model down","requestId":"r-1"}',
    })
    expect(action).toMatchObject({
      type: 'fail',
      error: { status: 503, code: 'MODEL_UNAVAILABLE', requestId: 'r-1' },
    })
    expect(actionFor({ event: 'error', data: 'oops' })).toMatchObject({ type: 'fail' })
  })

  it('ignores unknown events', () => {
    expect(actionFor({ event: 'ping', data: '{}' })).toBe('ignore')
  })
})

describe('askStream', () => {
  it('posts the question with the token and asks for an event stream', async () => {
    let seen: unknown = null
    server.use(
      http.post('*/api/ask', async ({ request }) => {
        seen = {
          body: await request.json(),
          auth: request.headers.get('Authorization'),
          accept: request.headers.get('Accept'),
        }
        return streamOf(
          'event: sources\ndata: {"passages":[]}\n\nevent: done\ndata: {"citations":[],"removedCitations":0,"warnings":[]}\n\n',
        )
      }),
    )
    const actions = await collect('Where is the policy?')
    expect(seen).toEqual({
      body: { question: 'Where is the policy?' },
      auth: 'Bearer tok',
      accept: 'text/event-stream',
    })
    expect(actions.map((action) => action.type)).toEqual(['sources', 'done'])
  })

  it('reports an error answered before the stream (normal JSON body)', async () => {
    server.use(
      http.post('*/api/ask', () =>
        HttpResponse.json({ code: 'FORBIDDEN', message: 'No.' }, { status: 403 }),
      ),
    )
    const [action] = await collect('Q')
    expect(action).toMatchObject({ type: 'fail', error: { status: 403, code: 'FORBIDDEN' } })
  })

  it('fails when the stream ends without a done event', async () => {
    server.use(http.post('*/api/ask', () => streamOf('event: sources\ndata: {"passages":[]}\n\n')))
    const actions = await collect('Q')
    expect(actions.at(-1)).toMatchObject({
      type: 'fail',
      error: { message: 'The answer stopped before it was complete.' },
    })
  })

  it('sends nothing after the first fail or done', async () => {
    server.use(
      http.post('*/api/ask', () =>
        streamOf(
          'event: token\ndata: bad\n\nevent: done\ndata: {"citations":[],"removedCitations":0,"warnings":[]}\n\n',
        ),
      ),
    )
    const actions = await collect('Q')
    expect(actions.map((action) => action.type)).toEqual(['fail'])
  })

  it('reports a network failure, but stays silent when the user aborted', async () => {
    server.use(http.post('*/api/ask', () => HttpResponse.error()))
    expect(await collect('Q')).toMatchObject([{ type: 'fail', error: { code: 'NETWORK_ERROR' } }])

    const controller = new AbortController()
    controller.abort()
    expect(await collect('Q', controller.signal)).toEqual([])
  })
})
