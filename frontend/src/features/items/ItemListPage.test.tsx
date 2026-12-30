import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { BOB, signInAs } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

describe('ItemListPage', () => {
  it('lists the items, newest first, with type, status and owner', async () => {
    renderRoute('/items')

    const table = await screen.findByRole('table', { name: 'Knowledge items' })
    const rows = within(table).getAllByRole('row').slice(1)
    expect(rows.map((row) => within(row).getAllByRole('cell')[0]?.textContent)).toEqual([
      'Remote work guidelines',
      'Mail server recovery',
      'Annual leave policy',
      'VPN outage recovery',
    ])
    const mailRow = rows[1]
    if (!mailRow) throw new Error('missing row')
    expect(within(mailRow).getByText('In review')).toBeInTheDocument()
    expect(within(mailRow).getByText('Disaster recovery')).toBeInTheDocument()
    expect(screen.getByText('Showing 4 of 4')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Annual leave policy' })).toHaveAttribute(
      'href',
      '/items/i-leave',
    )
  })

  it('filters by status and keeps the filter in the address', async () => {
    const { user, router } = renderRoute('/items')
    await screen.findByRole('table')

    const statusFilter = screen.getByRole('group', { name: 'Status' })
    await user.click(within(statusFilter).getByRole('button', { name: 'Published' }))
    expect(within(statusFilter).getByRole('button', { name: 'Published' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )

    expect(await screen.findByText('Showing 1 of 1')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Annual leave policy' })).toBeInTheDocument()
    expect(router.state.location.search).toBe('?status=PUBLISHED')
  })

  it('says when no item matches', async () => {
    renderRoute('/items?status=ARCHIVED')
    expect(await screen.findByText('No items match this filter.')).toBeInTheDocument()
  })

  it('offers "New item" to authors only', async () => {
    renderRoute('/items')
    expect(await screen.findByRole('link', { name: 'New item' })).toHaveAttribute(
      'href',
      '/items/new',
    )
  })

  it('hides "New item" from a reviewer', async () => {
    signInAs(BOB)
    renderRoute('/items')
    await screen.findByRole('table')
    expect(screen.queryByRole('link', { name: 'New item' })).not.toBeInTheDocument()
  })

  it('pages through the server 20 items at a time', async () => {
    const asked: string[] = []
    server.use(
      http.get('*/api/items', ({ request }) => {
        const url = new URL(request.url)
        asked.push(url.search)
        const page = Number(url.searchParams.get('page'))
        const items = Array.from({ length: page < 2 ? 20 : 5 }, (_, i) => ({
          id: `i-${String(page)}-${String(i)}`,
          title: `Item ${String(page * 20 + i + 1)}`,
          typeId: 't-policy',
          typeName: 'Policy',
          status: 'PUBLISHED',
          ownerId: 'u-1',
          ownerName: 'Owner',
          updatedAt: '2026-12-01T10:00:00Z',
        }))
        return HttpResponse.json({ items, total: 45 })
      }),
    )
    const { user, router } = renderRoute('/items')

    expect(await screen.findByText('Showing 20 of 45 · page 1 of 3')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled()
    await user.click(screen.getByRole('button', { name: 'Next' }))
    await user.click(screen.getByRole('button', { name: 'Next' }))

    expect(await screen.findByText('Showing 5 of 45 · page 3 of 3')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Item 45' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Next' })).toBeDisabled()
    expect(router.state.location.search).toBe('?page=2')
    expect(asked).toContain('?page=2&size=20')

    // Changing the status starts again at the first page.
    await user.click(screen.getByRole('button', { name: 'Draft' }))
    expect(router.state.location.search).toBe('?status=DRAFT')
  })
})
