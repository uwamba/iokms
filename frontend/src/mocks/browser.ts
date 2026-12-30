import { setupWorker } from 'msw/browser'

import { createDb } from './db'
import { createHandlers } from './handlers'

/** Mock API in the browser for `npm run dev:mock`; only /api is intercepted. */
export async function startMockApi(): Promise<void> {
  const worker = setupWorker(...createHandlers(createDb(), { tokenDelayMs: 60 }))
  await worker.start({ onUnhandledFrame: 'bypass', quiet: false })
}
