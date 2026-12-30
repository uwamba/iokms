import { describe, expect, it, vi } from 'vitest'

import { testConfig } from '@/test/render'

import { displayNameOf, oidcSettings } from './oidc'

describe('oidcSettings', () => {
  it('uses the configured realm and client and returns to the app origin', () => {
    expect(oidcSettings(testConfig, 'http://localhost:5173')).toMatchObject({
      authority: 'http://keycloak.test/realms/iokms',
      client_id: 'iokms-web',
      redirect_uri: 'http://localhost:5173/',
      post_logout_redirect_uri: 'http://localhost:5173/',
      scope: 'openid profile email',
    })
  })

  it('after sign-in, goes back to the page the user started from', () => {
    window.history.pushState({}, '', '/?code=abc&state=xyz')
    const navigate = vi.fn()
    const settings = oidcSettings(testConfig, window.location.origin, navigate)

    void settings.onSigninCallback?.({ state: { returnTo: '/items/new?x=1' } } as never)

    expect(navigate).toHaveBeenCalledWith('/items/new?x=1')
  })

  it('stays on the current path, without the sign-in parameters, when no safe page was kept', () => {
    window.history.pushState({}, '', '/me?code=abc&state=xyz')
    const navigate = vi.fn()
    const settings = oidcSettings(testConfig, window.location.origin, navigate)

    void settings.onSigninCallback?.({ state: { returnTo: 'https://evil.example' } } as never)
    void settings.onSigninCallback?.(undefined)

    expect(navigate).toHaveBeenNthCalledWith(1, '/me')
    expect(navigate).toHaveBeenNthCalledWith(2, '/me')
  })

  it('without a router, rewrites the address bar itself', () => {
    window.history.pushState({}, '', '/me?code=abc&state=xyz')
    const replaceState = vi.spyOn(window.history, 'replaceState')

    void oidcSettings(testConfig, window.location.origin).onSigninCallback?.(undefined)

    expect(replaceState).toHaveBeenCalledWith({}, document.title, '/me')
    expect(window.location.search).toBe('')
  })
})

describe('displayNameOf', () => {
  it.each([
    [{ name: 'Alice Uwase', preferred_username: 'alice' }, 'Alice Uwase'],
    [{ preferred_username: 'alice' }, 'alice'],
    [{ name: '' }, 'Signed in'],
    [undefined, 'Signed in'],
  ])('%o → %s', (profile, expected) => {
    expect(displayNameOf(profile)).toBe(expected)
  })
})
