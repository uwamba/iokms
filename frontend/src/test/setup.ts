import '@testing-library/jest-dom/vitest'

import { cleanup } from '@testing-library/react'
import { afterAll, afterEach, beforeAll, beforeEach, vi } from 'vitest'

import { createDb } from '@/mocks/db'
import { createHandlers } from '@/mocks/handlers'

import { setAuth } from './fakeAuth'
import { server } from './server'

vi.mock('react-oidc-context', async () => (await import('./fakeAuth')).fakeOidcModule)

beforeAll(() => {
  server.listen({ onUnhandledFrame: 'error' })
})
beforeEach(() => {
  setAuth()
  // A fresh mock API for every test; a test can still override a route with server.use().
  server.use(...createHandlers(createDb()))
})
afterEach(() => {
  cleanup()
  server.resetHandlers()
})
afterAll(() => {
  server.close()
})
