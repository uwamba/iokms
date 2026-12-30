import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

import type { Passage } from './api'

const leave: Passage = {
  id: 'p-1',
  itemId: 'i-leave',
  itemTitle: 'Annual leave policy',
  versionNumber: 1,
  excerpt: 'Staff get 18 working days.',
  score: 1,
  trust: {
    value: 0.86,
    badge: 'HIGH',
    factors: [{ kind: 'FRESHNESS', score: 0.85, explanation: 'confirmed 57 days ago' }],
  },
}

const event = (name: string, data: unknown) => `event: ${name}\ndata: ${JSON.stringify(data)}\n\n`

/** A stream the test controls: write events, then end it, at moments of its choosing. */
function controlledStream() {
  const encoder = new TextEncoder()
  let controller!: ReadableStreamDefaultController<Uint8Array>
  const stream = new ReadableStream<Uint8Array>({
    start(c) {
      controller = c
    },
  })
  server.use(
    http.post(
      '*/api/ask',
      () => new HttpResponse(stream, { headers: { 'Content-Type': 'text/event-stream' } }),
    ),
  )
  return {
    write: (name: string, data: unknown) => {
      controller.enqueue(encoder.encode(event(name, data)))
    },
    close: () => {
      controller.close()
    },
  }
}

async function ask(question: string) {
  const view = renderRoute('/ask')
  await view.user.type(await screen.findByLabelText('Your question'), question)
  await view.user.click(screen.getByRole('button', { name: 'Ask' }))
  return view
}

const progress = () =>
  screen.getAllByRole('status').find((element) => element.classList.contains('sr-only'))

describe('AskPage', () => {
  it('shows the sources before any answer text, then streams the tokens, then done', async () => {
    const stream = controlledStream()
    await ask('How many leave days?')

    stream.write('sources', { passages: [leave] })
    expect(await screen.findByRole('link', { name: /Annual leave policy/ })).toBeInTheDocument()
    expect(screen.getByText('Writing…')).toBeInTheDocument()
    expect(progress()).toHaveTextContent('Found 1 source. Writing the answer…')

    stream.write('token', { text: 'Staff get 18 ' })
    expect(await screen.findByText(/Staff get 18/)).toBeInTheDocument()
    stream.write('token', { text: 'days [1].' })
    expect(
      await screen.findByRole('link', { name: 'source 1: Annual leave policy' }),
    ).toHaveAttribute('href', '#source-p-1')
    expect(screen.getByRole('button', { name: 'Stop' })).toBeInTheDocument()

    stream.write('done', { citations: ['p-1'], removedCitations: 0, warnings: [] })
    stream.close()
    expect(await screen.findByText('Cited in the answer')).toBeInTheDocument()
    expect(progress()).toHaveTextContent('Answer complete.')
    expect(screen.queryByRole('button', { name: 'Stop' })).not.toBeInTheDocument()
  })

  it('answers from the mock with sources, a trust badge and its explanation', async () => {
    const { user } = await ask('How many days of annual leave do staff get?')

    const sources = await screen.findByRole('region', { name: 'Sources' })
    const card = within(sources).getAllByRole('listitem')[0]
    if (!card) throw new Error('no source card')
    expect(within(card).getByText('High trust · 86%')).toBeInTheDocument()
    await user.click(within(card).getByText('Why this trust?'))
    expect(within(card).getByText('confirmed 57 days ago, cycle 365 days')).toBeVisible()
    expect(await screen.findByText('Cited in the answer')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'source 1: Annual leave policy' })).toBeInTheDocument()
  })

  it('warns about a low-trust source', async () => {
    await ask('VPN gateway is down')

    expect(await screen.findByText('Low trust · 38%')).toBeInTheDocument()
    expect(
      screen.getByText('Low trust: check this source before relying on it.'),
    ).toBeInTheDocument()
    const warnings = await screen.findByRole('list', { name: 'Warnings' })
    expect(warnings).toHaveTextContent('“VPN outage recovery” has low trust')
  })

  it('hides a citation the answer check removed, and says so', async () => {
    await ask('annual leave, invent something')

    expect(
      await screen.findByText('1 citation was removed because it pointed to no source.'),
    ).toBeInTheDocument()
    const answer = screen.getByRole('article', { name: 'Answer' })
    expect(answer).not.toHaveTextContent('[9]')
    expect(within(answer).getByRole('link', { name: /source 1/ })).toBeInTheDocument()
  })

  it('says plainly when no passage matches, without an answer', async () => {
    await ask('xylophone quantum')

    expect(
      await screen.findByText(/No passage you may see matches this question/),
    ).toBeInTheDocument()
    expect(screen.queryByRole('article', { name: 'Answer' })).not.toBeInTheDocument()
    expect(progress()).toHaveTextContent('No matching passages were found.')
  })

  it('shows a mid-stream failure with its reference and keeps the partial answer', async () => {
    await ask('annual leave crash')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Service unavailable')
    expect(alert).toHaveTextContent('mock-ask-1')
    expect(within(alert).getByRole('button', { name: 'Try again' })).toBeInTheDocument()
    expect(screen.getByRole('article', { name: 'Answer' })).toHaveTextContent('Staff get 18')
  })

  it('stops the stream on request', async () => {
    const stream = controlledStream()
    const { user } = await ask('leave')
    stream.write('sources', { passages: [leave] })
    stream.write('token', { text: 'Staff get ' })
    const answer = await screen.findByRole('article', { name: 'Answer' })
    await within(answer).findByText(/Staff get/)

    await user.click(screen.getByRole('button', { name: 'Stop' }))

    expect(await screen.findByText('You stopped the answer here.')).toBeInTheDocument()
    expect(progress()).toHaveTextContent('Stopped.')
    expect(screen.getByRole('button', { name: 'Ask' })).toBeEnabled()
  })

  it('sends with Enter and adds a line with Shift+Enter', async () => {
    let asked = 0
    server.use(
      http.post('*/api/ask', () => {
        asked += 1
        return HttpResponse.json({ code: 'X', message: 'stop here' }, { status: 503 })
      }),
    )
    const { user } = renderRoute('/ask')
    const box = await screen.findByLabelText('Your question')

    await user.type(box, 'first line{Shift>}{Enter}{/Shift}second')
    expect(box).toHaveValue('first line\nsecond')
    expect(asked).toBe(0)

    await user.type(box, '{Enter}')
    await screen.findByRole('alert')
    expect(asked).toBe(1)
  })

  it('offers to sign in again when the session ended (401 before the stream)', async () => {
    server.use(
      http.post('*/api/ask', () =>
        HttpResponse.json({ code: 'UNAUTHENTICATED', message: 'No token' }, { status: 401 }),
      ),
    )
    await ask('leave')
    expect(await screen.findByRole('button', { name: 'Sign in again' })).toBeInTheDocument()
  })

  it('does not send an empty question', async () => {
    renderRoute('/ask')
    expect(await screen.findByRole('button', { name: 'Ask' })).toBeDisabled()
  })
})
