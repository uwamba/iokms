import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'

import { setAuth, userFor, ALICE } from '@/test/fakeAuth'
import { renderRoute } from '@/test/render'
import { server } from '@/test/server'

import type { Me } from './me'

const alice: Me = {
  id: 'u-1',
  username: 'alice',
  displayName: 'Alice Uwase',
  department: 'Human Resources',
  roles: ['author', 'reviewer'],
  clearance: 'CONFIDENTIAL',
}

describe('MePage', () => {
  it('shows a loading state, then the profile from GET /api/me', async () => {
    let authorization: string | null = null
    server.use(
      http.get('*/api/me', ({ request }) => {
        authorization = request.headers.get('Authorization')
        return HttpResponse.json(alice)
      }),
    )

    renderRoute('/me')

    expect(await screen.findByRole('status', { name: 'Loading profile' })).toBeInTheDocument()
    const card = (await screen.findByText('Human Resources')).closest('[data-slot="card"]')
    if (!(card instanceof HTMLElement)) throw new Error('profile card not found')
    expect(within(card).getByText('Alice Uwase')).toBeInTheDocument()
    expect(within(card).getByText('alice')).toBeInTheDocument()
    expect(within(card).getByText('CONFIDENTIAL')).toBeInTheDocument()
    expect(within(card).getByText('author')).toBeInTheDocument()
    expect(within(card).getByText('reviewer')).toBeInTheDocument()
    expect(authorization).toBe(`Bearer ${userFor(ALICE).access_token}`)
  })

  it('says when the user has no roles', async () => {
    server.use(http.get('*/api/me', () => HttpResponse.json({ ...alice, roles: [] })))
    renderRoute('/me')
    expect(await screen.findByText('None')).toBeInTheDocument()
  })

  it('shows a 503 with its reference and retries on request', async () => {
    let calls = 0
    server.use(
      http.get('*/api/me', () => {
        calls += 1
        return calls === 1
          ? HttpResponse.json(
              { code: 'DEPENDENCY_DOWN', message: 'The directory is down.', requestId: 'req-503' },
              { status: 503 },
            )
          : HttpResponse.json(alice)
      }),
    )
    const { user } = renderRoute('/me')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Service unavailable')
    expect(alert).toHaveTextContent('req-503')

    await user.click(within(alert).getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('Human Resources')).toBeInTheDocument()
    expect(calls).toBe(2)
  })

  it('offers to sign in again on 401', async () => {
    const auth = setAuth()
    server.use(
      http.get('*/api/me', () =>
        HttpResponse.json({ code: 'UNAUTHENTICATED', message: 'No valid token' }, { status: 401 }),
      ),
    )
    const { user } = renderRoute('/me')

    await user.click(await screen.findByRole('button', { name: 'Sign in again' }))
    expect(auth.signinRedirect).toHaveBeenCalledOnce()
    // Back to this page afterwards, not Home.
    expect(auth.signinRedirect).toHaveBeenCalledWith({
      state: { returnTo: expect.any(String) as string },
    })
  })
})
