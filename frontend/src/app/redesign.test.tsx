import { screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'

import { renderRoute } from '@/test/render'

import { THEME_STORAGE_KEY } from './theme'

afterEach(() => {
  localStorage.clear()
  document.documentElement.classList.remove('dark')
})

describe('app shell', () => {
  it('switches between light and dark and remembers the choice', async () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'light')
    const { user } = renderRoute('/')

    await user.click(screen.getByRole('button', { name: 'Switch to dark mode' }))
    expect(document.documentElement).toHaveClass('dark')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark')

    await user.click(screen.getByRole('button', { name: 'Switch to light mode' }))
    expect(document.documentElement).not.toHaveClass('dark')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light')
  })

  it('shows the signed-in user and their roles in the sidebar', () => {
    renderRoute('/')
    const sidebar = screen.getByRole('complementary')
    expect(within(sidebar).getByText('Alice Uwase')).toBeInTheDocument()
    expect(within(sidebar).getByText('Author · Reader')).toBeInTheDocument()
  })

  it('opens and closes the phone menu', async () => {
    const { user } = renderRoute('/')
    const open = screen.getByRole('button', { name: 'Open menu' })
    expect(open).toHaveAttribute('aria-expanded', 'false')

    await user.click(open)
    expect(open).toHaveAttribute('aria-expanded', 'true')
    await user.keyboard('{Escape}')
    expect(open).toHaveAttribute('aria-expanded', 'false')
  })
})

describe('home page', () => {
  it('shows the counts at a glance and recent items', async () => {
    renderRoute('/')
    const glance = screen.getByRole('region', { name: 'At a glance' })
    expect(await within(glance).findByText('Waiting for review')).toBeInTheDocument()
    expect(await screen.findByRole('link', { name: /Annual leave policy/ })).toHaveAttribute(
      'href',
      '/items/i-leave',
    )
  })

  it('hands a question to the Ask page, which answers it at once (also under StrictMode)', async () => {
    const { user, router } = renderRoute('/', { strict: true })

    await user.type(screen.getByLabelText('Ask a question'), 'annual leave days')
    await user.click(screen.getByRole('button', { name: 'Ask' }))

    expect(await screen.findByRole('region', { name: 'Sources' })).toBeInTheDocument()
    expect(screen.getByLabelText('Your question')).toHaveValue('annual leave days')
    expect(router.state.location.search).toBe('')
  })
})

describe('item list search', () => {
  it('filters the list by the words typed', async () => {
    const { user } = renderRoute('/items')
    await screen.findByRole('table')

    await user.type(screen.getByLabelText('Search items on this page'), 'vpn')

    expect(screen.getByText('Showing 1 of 4')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'VPN outage recovery' })).toBeInTheDocument()

    await user.clear(screen.getByLabelText('Search items on this page'))
    await user.type(screen.getByLabelText('Search items on this page'), 'nothing like this')
    expect(screen.getByText('No items match this filter.')).toBeInTheDocument()
  })
})
