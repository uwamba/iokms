import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { BOB, signInAs } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

describe('ReviewQueuePage', () => {
  it('lists the items waiting for review with approve and send back', async () => {
    signInAs(BOB)
    renderRoute('/reviews')

    const table = await screen.findByRole('table', { name: 'Items waiting for review' })
    expect(within(table).getByText('Mail server recovery')).toBeInTheDocument()
    expect(
      within(table).getByRole('button', { name: 'Approve: Mail server recovery' }),
    ).toBeInTheDocument()
    expect(
      within(table).getByRole('button', { name: 'Send back: Mail server recovery' }),
    ).toBeInTheDocument()
  })

  it('removes an approved item from the queue', async () => {
    signInAs(BOB)
    const { user } = renderRoute('/reviews')

    await user.click(await screen.findByRole('button', { name: 'Approve: Mail server recovery' }))

    expect(await screen.findByText('Nothing is waiting for review.')).toBeInTheDocument()
  })

  it('removes an item sent back to its author', async () => {
    signInAs(BOB)
    const { user } = renderRoute('/reviews')

    await user.click(await screen.findByRole('button', { name: 'Send back: Mail server recovery' }))

    expect(await screen.findByText('Nothing is waiting for review.')).toBeInTheDocument()
  })

  it('shows the error when the queue cannot load', async () => {
    signInAs(BOB)
    server.use(
      http.get('*/api/reviews', () =>
        HttpResponse.json({ code: 'FORBIDDEN', message: 'Reviewers only.' }, { status: 403 }),
      ),
    )
    renderRoute('/reviews')
    expect(await screen.findByRole('alert')).toHaveTextContent('Not allowed')
  })

  it('shows the review queue link to reviewers only', async () => {
    renderRoute('/')
    expect(screen.queryByRole('link', { name: 'Review queue' })).not.toBeInTheDocument()

    signInAs(BOB)
    renderRoute('/')
    expect(await screen.findByRole('link', { name: 'Review queue' })).toBeInTheDocument()
  })
})
