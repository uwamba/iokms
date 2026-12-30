import { useMemo } from 'react'
import { useAuth } from 'react-oidc-context'

import { useConfig } from '@/app/config'

import { createHttpClient, type HttpClient } from './http'

/** The HTTP client bound to the signed-in user's access token. */
export function useApi(): HttpClient {
  const { apiBaseUrl } = useConfig()
  const token = useAuth().user?.access_token
  return useMemo(() => createHttpClient(apiBaseUrl, () => token), [apiBaseUrl, token])
}
