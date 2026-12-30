import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { setAuth } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'

describe('routes', () => {
  it('shows the home page inside the layout with the user name', () => {
    renderRoute('/')

    expect(
      screen.getByRole('heading', { level: 1, name: /^Good (morning|afternoon|evening), Alice$/ }),
    ).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Main' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Home' })).toHaveAttribute('aria-current', 'page')
  })

  it('shows the not-found page for an unknown address', () => {
    renderRoute('/no/such/page')
    expect(screen.getByRole('heading', { name: 'Page not found' })).toBeInTheDocument()
  })

  it('signs the user out from the header', async () => {
    const auth = setAuth()
    const { user } = renderRoute('/')

    await user.click(screen.getByRole('button', { name: 'Sign out' }))
    expect(auth.signoutRedirect).toHaveBeenCalledOnce()
  })

  it('protects every page', () => {
    const auth = setAuth({ isAuthenticated: false, user: null })
    renderRoute('/no/such/page')

    expect(screen.queryByRole('navigation')).not.toBeInTheDocument()
    expect(auth.signinRedirect).toHaveBeenCalledOnce()
  })
})
