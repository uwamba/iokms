import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { StrictMode } from 'react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'

import { ConfigContext, type AppConfig } from '@/app/config'
import { routes } from '@/app/routes'

export const testConfig: AppConfig = {
  oidcAuthority: 'http://keycloak.test/realms/iokms',
  oidcClientId: 'iokms-web',
  apiBaseUrl: '/api',
}

interface RenderOptions {
  /** Render inside <StrictMode>, as main.tsx does, to catch effects that are not repeat-safe. */
  readonly strict?: boolean
  /** Pass vi.advanceTimersByTime when the test uses fake timers. */
  readonly advanceTimers?: (ms: number) => unknown
}

/** Renders the real route tree at the given path, without retries. */
export function renderRoute(path: string, options: RenderOptions = {}) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const user = userEvent.setup(
    options.advanceTimers ? { advanceTimers: options.advanceTimers } : {},
  )
  const tree = (
    <ConfigContext value={testConfig}>
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </ConfigContext>
  )
  const result = render(options.strict ? <StrictMode>{tree}</StrictMode> : tree)
  return { ...result, user, router }
}
