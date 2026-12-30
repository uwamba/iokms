import { QueryClientProvider } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { AuthProvider } from 'react-oidc-context'

import { oidcSettings, type ReturnNavigator } from './auth/oidc'
import { ConfigContext, type AppConfig } from './config'
import { createQueryClient } from './queryClient'

interface AppProvidersProps {
  readonly config: AppConfig
  /** Where sign-in returns to the page the user started on; the router's navigate. */
  readonly onSignedIn?: ReturnNavigator
  readonly children: ReactNode
}

export function AppProviders({ config, onSignedIn, children }: AppProvidersProps) {
  const [queryClient] = useState(createQueryClient)
  const [authSettings] = useState(() => oidcSettings(config, window.location.origin, onSignedIn))

  return (
    <ConfigContext value={config}>
      <AuthProvider {...authSettings}>
        <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
      </AuthProvider>
    </ConfigContext>
  )
}
