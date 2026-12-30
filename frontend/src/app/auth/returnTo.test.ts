import { describe, expect, it, vi } from 'vitest'

import { currentPath, safeReturnTo, signInHere } from './returnTo'

describe('safeReturnTo', () => {
  it.each(['/', '/items/new', '/items?status=DRAFT', '/ask?q=leave#answer'])(
    'accepts the app path %j',
    (path) => {
      expect(safeReturnTo({ returnTo: path })).toBe(path)
    },
  )

  it.each([
    'https://evil.example/phish',
    '//evil.example',
    '/\\evil.example',
    'javascript:alert(1)',
    'items/new',
    '',
  ])('refuses %j, so the state cannot become an open redirect', (path) => {
    expect(safeReturnTo({ returnTo: path })).toBeUndefined()
  })

  it.each([undefined, null, 'returnTo', 42, {}, { returnTo: 7 }])(
    'ignores the state %j',
    (state) => {
      expect(safeReturnTo(state)).toBeUndefined()
    },
  )
})

describe('signInHere', () => {
  it('sends the current page, with its query and hash, in the sign-in state', async () => {
    window.history.pushState({}, '', '/items/new?type=t-dr#basics')
    const signinRedirect = vi.fn(() => Promise.resolve())

    await signInHere({ signinRedirect })

    expect(currentPath()).toBe('/items/new?type=t-dr#basics')
    expect(signinRedirect).toHaveBeenCalledWith({
      state: { returnTo: '/items/new?type=t-dr#basics' },
    })
  })
})
