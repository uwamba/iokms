import { describe, expect, it } from 'vitest'

import { ConfigError, parseConfig } from './config'

const valid = {
  VITE_OIDC_AUTHORITY: 'http://localhost:8180/realms/iokms',
  VITE_OIDC_CLIENT_ID: 'iokms-web',
  VITE_API_BASE_URL: '/api/',
}

describe('parseConfig', () => {
  it('reads valid settings and trims the trailing slash of the API path', () => {
    expect(parseConfig(valid)).toEqual({
      oidcAuthority: 'http://localhost:8180/realms/iokms',
      oidcClientId: 'iokms-web',
      apiBaseUrl: '/api',
    })
  })

  it('defaults the API path to /api', () => {
    const withoutBase = {
      VITE_OIDC_AUTHORITY: valid.VITE_OIDC_AUTHORITY,
      VITE_OIDC_CLIENT_ID: valid.VITE_OIDC_CLIENT_ID,
    }
    expect(parseConfig(withoutBase).apiBaseUrl).toBe('/api')
  })

  it('lists every missing or invalid setting', () => {
    const call = () => parseConfig({ VITE_OIDC_AUTHORITY: 'not a url' })
    expect(call).toThrow(ConfigError)
    expect(call).toThrow(/VITE_OIDC_AUTHORITY.*VITE_OIDC_CLIENT_ID/)
  })
})
