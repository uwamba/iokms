import { describe, expect, it } from 'vitest'

import { fakeJwt } from '@/test/fakeAuth'

import { hasRole, viewerFromToken } from './viewer'

describe('viewerFromToken', () => {
  it('reads the subject and realm roles from the payload', () => {
    const token = fakeJwt({ sub: 'u-1', realm_access: { roles: ['reader', 'reviewer'] } })
    const viewer = viewerFromToken(token)
    expect(viewer).toEqual({ userId: 'u-1', roles: ['reader', 'reviewer'] })
    expect(hasRole(viewer, 'reviewer')).toBe(true)
    expect(hasRole(viewer, 'admin')).toBe(false)
  })

  it('decodes base64url payloads (- and _ characters)', () => {
    // "?>?" encodes to "Pz4/" in base64, "Pz4_" in base64url.
    expect(viewerFromToken(fakeJwt({ sub: '?>?' })).userId).toBe('?>?')
  })

  it('has no roles when the token has none', () => {
    expect(viewerFromToken(fakeJwt({ sub: 'u-2' }))).toEqual({ userId: 'u-2', roles: [] })
  })

  it.each([undefined, '', 'not-a-jwt', 'a.!!!.c', `x.${btoa('"just a string"')}.y`])(
    'is an anonymous viewer for %j',
    (token) => {
      expect(viewerFromToken(token)).toEqual({ userId: '', roles: [] })
    },
  )
})
