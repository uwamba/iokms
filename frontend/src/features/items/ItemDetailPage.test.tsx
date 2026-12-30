import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { BOB, CARINE, signInAs } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

describe('ItemDetailPage', () => {
  it('shows the published version with field labels and the access policy', async () => {
    renderRoute('/items/i-leave')

    expect(await screen.findByRole('heading', { name: 'Annual leave policy' })).toBeInTheDocument()
    expect(screen.getByText('Published')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Published · version 1' })).toBeInTheDocument()
    expect(screen.getByText('Effective date')).toBeInTheDocument()
    expect(screen.getByText('2026-01-01')).toBeInTheDocument()
    expect(screen.getByText('Everyone signed in')).toBeInTheDocument()
    expect(screen.getByText('INTERNAL')).toBeInTheDocument()
    expect(screen.getByText(/Policy · owned by Carine Mukamana/)).toBeInTheDocument()
  })

  it('lets an author start a new version of a published item', async () => {
    renderRoute('/items/i-leave')
    expect(await screen.findByRole('link', { name: 'Edit (new version)' })).toHaveAttribute(
      'href',
      '/items/i-leave/edit',
    )
    expect(screen.queryByRole('button', { name: 'Approve' })).not.toBeInTheDocument()
  })

  it('lets the owner submit a draft for review', async () => {
    signInAs(CARINE)
    const { user } = renderRoute('/items/i-remote')

    expect(await screen.findByRole('link', { name: 'Edit draft' })).toBeInTheDocument()
    expect(screen.getByText('managers')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Submit for review' }))

    expect(await screen.findByText('In review')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Submit for review' })).not.toBeInTheDocument()
  })

  it('hides draft actions from someone who does not own the draft', async () => {
    renderRoute('/items/i-remote')
    await screen.findByRole('heading', { name: 'Remote work guidelines' })
    expect(screen.queryByRole('button', { name: 'Submit for review' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Edit draft' })).not.toBeInTheDocument()
  })

  it('lets a reviewer approve an item in review', async () => {
    signInAs(BOB)
    const { user } = renderRoute('/items/i-mail')

    await user.click(await screen.findByRole('button', { name: 'Approve' }))

    expect(await screen.findByText('Published')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Published · version 1' })).toBeInTheDocument()
  })

  it('shows the error when the state refuses the move (409)', async () => {
    signInAs(BOB)
    server.use(
      http.post('*/api/items/:id/reject', () =>
        HttpResponse.json(
          { code: 'ILLEGAL_TRANSITION', message: 'Already approved by someone else.' },
          { status: 409 },
        ),
      ),
    )
    const { user } = renderRoute('/items/i-mail')
    await user.click(await screen.findByRole('button', { name: 'Send back' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Already approved by someone else.')
  })

  it('shows 404 for a missing or hidden item', async () => {
    renderRoute('/items/secret')
    expect(await screen.findByRole('alert')).toHaveTextContent('Not found')
  })
})
