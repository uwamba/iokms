// @vitest-environment happy-dom
// happy-dom, because jsdom files cannot pass through MSW's fetch interception.
import { act, fireEvent, screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { BOB, signInAs } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

import { POLL_INTERVAL_MS } from './api'

const pdf = (name: string, bytes = 4000) =>
  new File(['x'.repeat(bytes)], name, { type: 'application/pdf' })

/** Lets the polling run `times` more rounds. */
async function poll(times: number) {
  for (let i = 0; i < times; i++) {
    await act(() => vi.advanceTimersByTimeAsync(POLL_INTERVAL_MS))
  }
}

/** Polls until `ready` holds, at most `max` rounds; robust to how many checks already ran. */
async function pollUntil(ready: () => boolean, max = 15) {
  for (let i = 0; i < max && !ready(); i++) {
    await poll(1)
  }
  if (!ready()) throw new Error('state never reached')
}

const hasText = (fileName: string, text: string) => () =>
  within(jobCard(fileName)).queryByText(text) !== null

function jobCard(fileName: string): HTMLElement {
  const list = screen.getByRole('list', { name: 'Uploaded files' })
  const card = within(list).getByText(fileName).closest('li')
  if (!card) throw new Error(`no job for ${fileName}`)
  return card
}

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
})
afterEach(() => {
  vi.useRealTimers()
})

async function openLeavePolicy() {
  const view = renderRoute('/items/i-leave', { advanceTimers: vi.advanceTimersByTime })
  await screen.findByRole('heading', { name: 'Files' })
  return view
}

describe('FilesSection', () => {
  it('shows the files already processed', async () => {
    await openLeavePolicy()

    await screen.findByText('leave-policy-2026.pdf')
    const job = jobCard('leave-policy-2026.pdf')
    expect(within(job).getByText('Done')).toBeInTheDocument()
    expect(within(job).getByRole('status')).toHaveTextContent('Done: 14 passages indexed.')
  })

  it('uploads a file (202) and follows its job through the six steps until done', async () => {
    let checks = 0
    server.events.on('request:start', ({ request }) => {
      if (request.url.endsWith('/items/i-leave/ingestions')) checks += 1
    })
    const { user } = await openLeavePolicy()

    await user.upload(screen.getByLabelText('Choose a file or drop it here'), pdf('runbook.pdf'))
    expect(screen.getByText(/Selected:/)).toHaveTextContent('runbook.pdf (3.9 KB)')
    await user.click(screen.getByRole('button', { name: 'Upload' }))

    expect(
      await screen.findByText(
        'runbook.pdf was uploaded. Processing has started; its progress is shown below.',
      ),
    ).toBeInTheDocument()

    await screen.findByText('runbook.pdf', { selector: 'li span' })
    await poll(1)
    expect(within(jobCard('runbook.pdf')).getByRole('status')).toHaveTextContent(/^Step \d of 6:/)

    await pollUntil(hasText('runbook.pdf', 'Done'))
    const card = jobCard('runbook.pdf')
    expect(within(card).getByText('Done')).toBeInTheDocument()
    expect(within(card).getByRole('status')).toHaveTextContent('Done: 5 passages indexed.')
    const steps = within(card).getByRole('list', { name: 'Processing steps for runbook.pdf' })
    expect(within(steps).getAllByText('(done)')).toHaveLength(6)

    // Every job is finished, so the page stops checking.
    const checksWhenDone = checks
    await poll(5)
    expect(checks).toBe(checksWhenDone)
    server.events.removeAllListeners()
  })

  it('marks the current step for assistive technology while processing', async () => {
    const { user } = await openLeavePolicy()
    await user.upload(screen.getByLabelText('Choose a file or drop it here'), pdf('a.pdf'))
    await user.click(screen.getByRole('button', { name: 'Upload' }))
    await screen.findByText('a.pdf', { selector: 'li span' })
    await poll(2)

    const steps = within(jobCard('a.pdf')).getByRole('list', { name: 'Processing steps for a.pdf' })
    const current = within(steps)
      .getAllByRole('listitem')
      .filter((step) => step.getAttribute('aria-current') === 'step')
    expect(current).toHaveLength(1)
  })

  it('retries a failing file, then reports the dead-letter queue', async () => {
    const { user } = await openLeavePolicy()
    await user.upload(screen.getByLabelText('Choose a file or drop it here'), pdf('fail-scan.pdf'))
    await user.click(screen.getByRole('button', { name: 'Upload' }))
    await screen.findByText('fail-scan.pdf', { selector: 'li span' })

    await pollUntil(hasText('fail-scan.pdf', 'Retrying'))
    expect(within(jobCard('fail-scan.pdf')).getByRole('status')).toHaveTextContent(
      /^Attempt 1 of 3 failed at “Extract text”/,
    )

    await pollUntil(hasText('fail-scan.pdf', 'Needs an administrator'))
    const card = jobCard('fail-scan.pdf')
    expect(within(card).getByText('Needs an administrator')).toBeInTheDocument()
    expect(within(card).getByRole('status')).toHaveTextContent(
      'Stopped after 3 attempts at “Extract text”: The text could not be read from this file. An administrator has been notified; the original file is kept.',
    )
  })

  it('refuses a file of the wrong type before sending anything', async () => {
    let uploads = 0
    server.events.on('request:start', ({ request }) => {
      if (request.method === 'POST') uploads += 1
    })
    const { user } = await openLeavePolicy()

    const exe = new File(['MZ'], 'setup.exe', { type: 'application/x-msdownload' })
    fireEvent.change(screen.getByLabelText('Choose a file or drop it here'), {
      target: { files: [exe] },
    })

    expect(
      screen.getByText('setup.exe must be a PDF, DOCX, ODT, TXT, MD, HTML or CSV file'),
    ).toBeInTheDocument()
    expect(screen.getByLabelText('Choose a file or drop it here')).toHaveAttribute(
      'aria-invalid',
      'true',
    )
    await user.click(screen.getByRole('button', { name: 'Upload' }))
    expect(uploads).toBe(0)
    server.events.removeAllListeners()
  })

  it('shows the server reason when it refuses the file (422)', async () => {
    server.use(
      http.post('*/api/items/:id/files', () =>
        HttpResponse.json(
          {
            code: 'FIELD_INVALID',
            message: 'The file was refused.',
            details: [{ field: 'file', reason: 'contains a macro and was blocked' }],
          },
          { status: 422 },
        ),
      ),
    )
    const { user } = await openLeavePolicy()
    await user.upload(screen.getByLabelText('Choose a file or drop it here'), pdf('macro.pdf'))
    await user.click(screen.getByRole('button', { name: 'Upload' }))

    expect(
      await screen.findByText('macro.pdf contains a macro and was blocked'),
    ).toBeInTheDocument()
  })

  it('shows other upload failures with a retry', async () => {
    server.use(
      http.post('*/api/items/:id/files', () =>
        HttpResponse.json({ code: 'STORE_DOWN', message: 'File server is down.' }, { status: 503 }),
      ),
    )
    const { user } = await openLeavePolicy()
    await user.upload(screen.getByLabelText('Choose a file or drop it here'), pdf('a.pdf'))
    await user.click(screen.getByRole('button', { name: 'Upload' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Service unavailable')
    expect(within(alert).getByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })

  it('accepts a dropped file', async () => {
    await openLeavePolicy()
    const zone = screen.getByText('Choose a file or drop it here').parentElement
    if (!zone) throw new Error('no drop zone')

    fireEvent.dragOver(zone, { dataTransfer: { files: [] } })
    fireEvent.drop(zone, { dataTransfer: { files: [pdf('dropped.pdf')] } })

    expect(screen.getByText(/Selected:/)).toHaveTextContent('dropped.pdf')
  })

  it('offers no upload to someone without the author role', async () => {
    signInAs(BOB)
    await openLeavePolicy()
    expect(await screen.findByText('leave-policy-2026.pdf')).toBeInTheDocument()
    expect(screen.queryByLabelText('Choose a file or drop it here')).not.toBeInTheDocument()
  })
})
