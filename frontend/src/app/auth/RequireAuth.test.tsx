import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { setAuth, setAuthParamsInUrl } from '@/test/fakeAuth'

import { RequireAuth } from './RequireAuth'

const signedOut = { isAuthenticated: false, user: null }

function renderGuarded() {
  return render(
    <RequireAuth>
      <p>Secret page</p>
    </RequireAuth>,
  )
}

describe('RequireAuth', () => {
  it('shows the page to a signed-in user', () => {
    renderGuarded()
    expect(screen.getByText('Secret page')).toBeInTheDocument()
  })

  it('waits while the sign-in state is loading', () => {
    const auth = setAuth({ ...signedOut, isLoading: true })
    renderGuarded()

    expect(screen.getByRole('status')).toHaveTextContent('Signing in')
    expect(screen.queryByText('Secret page')).not.toBeInTheDocument()
    expect(auth.signinRedirect).not.toHaveBeenCalled()
  })

  it('sends a signed-out user to Keycloak, remembering the page they asked for', () => {
    window.history.pushState({}, '', '/items/new?type=t-dr')
    const auth = setAuth(signedOut)
    renderGuarded()

    expect(auth.signinRedirect).toHaveBeenCalledOnce()
    expect(auth.signinRedirect).toHaveBeenCalledWith({
      state: { returnTo: '/items/new?type=t-dr' },
    })
    expect(screen.queryByText('Secret page')).not.toBeInTheDocument()
  })

  it('does not redirect again while returning from Keycloak', () => {
    const auth = setAuth(signedOut)
    setAuthParamsInUrl(true)
    renderGuarded()

    expect(auth.signinRedirect).not.toHaveBeenCalled()
  })

  it('shows a sign-in failure and lets the user try again', async () => {
    const auth = setAuth({ ...signedOut, error: new Error('Invalid state') })
    renderGuarded()

    expect(screen.getByRole('alert')).toHaveTextContent('Invalid state')
    expect(auth.signinRedirect).not.toHaveBeenCalled()

    await userEvent.setup().click(screen.getByRole('button', { name: 'Try again' }))
    expect(auth.signinRedirect).toHaveBeenCalledOnce()
  })
})
