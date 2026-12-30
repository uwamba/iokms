import './index.css'

import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, RouterProvider } from 'react-router'

import { AppProviders } from './app/AppProviders'
import { parseConfig } from './app/config'
import { routes } from './app/routes'

const container = document.getElementById('root')
if (!container) {
  throw new Error('Missing #root element')
}

const config = parseConfig(import.meta.env)
const router = createBrowserRouter(routes)

// `npm run dev:mock`: answer /api from an in-memory mock until the backend serves it.
if (import.meta.env.DEV && import.meta.env.VITE_API_MOCK === 'true') {
  const { startMockApi } = await import('./mocks/browser')
  await startMockApi()
}

createRoot(container).render(
  <StrictMode>
    <AppProviders
      config={config}
      onSignedIn={(path) => void router.navigate(path, { replace: true })}
    >
      <RouterProvider router={router} />
    </AppProviders>
  </StrictMode>,
)
