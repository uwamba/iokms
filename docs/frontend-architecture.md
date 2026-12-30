# Frontend architecture

How the IOKMS web app works inside. For setup, scripts, packages and the file list see
[frontend/README.md](../frontend/README.md); for every request and response see
[api-contract.md](api-contract.md).

## 1. The big picture

```
 Browser (React SPA)                                  Server side
 ┌──────────────────────────────────────────┐
 │ Page (features/*)                         │
 │   │ hooks: useItems, useAsk, …            │
 │   ▼                                       │
 │ TanStack Query ── http.ts ──────────────────────►  /api/*   Spring Boot backend
 │   (cache, retry,   Bearer token, Zod      │  JSON          (API + worker)
 │    polling)        check, ApiError        │  ◄──────────
 │                                           │
 │ useAsk ── askStream.ts ── sse.ts ───────────────►  POST /api/ask
 │   (state machine)   fetch + stream reader │  ◄──────────  text/event-stream
 │                                           │
 │ react-oidc-context ─────────────────────────────►  Keycloak (code flow + PKCE)
 └──────────────────────────────────────────┘
```

The app never decides what a user may see or do. It shows or hides buttons from the token's roles
so the screen makes sense, and the backend checks every call (401, 403, and 404 for hidden items).

## 2. Start-up

1. `index.html` runs a few lines that set dark mode before the first paint (no white flash).
2. `main.tsx` validates the `VITE_*` settings (`app/config.ts`); a wrong setting stops the app with
   a message listing every problem.
3. It creates the router from `app/routes.tsx`. Feature pages are loaded only when first visited
   (`lazy`), so the first screen downloads little.
4. With `dev:mock`, it starts the MSW service worker before rendering (development only; the mock
   is not in the production bundle).
5. `AppProviders` wraps everything in the settings context, the Keycloak provider and TanStack Query.

## 3. Sign-in and roles

| Piece | File | What it does |
|---|---|---|
| Keycloak settings | `app/auth/oidc.ts` | Authorization code flow with PKCE, public client `iokms-web`, silent renewal |
| Guard | `app/auth/RequireAuth.tsx` | Every page is behind sign-in; signed-out users go to Keycloak |
| Return to the page | `app/auth/returnTo.ts` | The requested path travels in the OIDC `state`; after sign-in the router moves there |
| Roles for display | `app/auth/viewer.ts` | Reads `sub` and `realm_access.roles` from the access token (signature not checked here) |
| Admin pages | `app/auth/RequireRole.tsx` | Shows "Administrators only" to users without the role |

Sign-in, step by step:

1. `RequireAuth` sees no user and calls `signInHere()`, which records `/items/new?x=1#top` (for
   example) in the sign-in state and redirects to Keycloak.
2. After the login, Keycloak redirects to `/?code=…&state=…`.
3. `react-oidc-context` exchanges the code for tokens and calls `onSigninCallback`, which navigates
   the router to the recorded path. Only paths inside the app are accepted (`/…`, not `//…`,
   `https://…` or `javascript:`), so a crafted link cannot send users to another site.
4. The "Sign in again" button shown after a 401 does the same, so the user comes back where they were.

## 4. Talking to the API

`api/http.ts` is the only place that calls `fetch` for JSON endpoints:

- adds `Authorization: Bearer <access token>` (from `useApi()`);
- turns every failure into an `ApiError` with `status`, `code`, `message`, `requestId` and
  `details` (the one error body of spec D6 §3), also when the body is not JSON or the network fails
  (status 0);
- checks every successful response against a Zod schema, so a change in the backend's answer shows
  up at once as "The server sent an unexpected response" instead of a broken page.

Each feature declares its schemas next to its hooks in `features/<name>/api.ts`.

Errors are shown in one place, `components/ErrorMessage.tsx`, with the words from
`describeError.ts`:

| Status | Title shown | Offered action |
|---|---|---|
| 401 | Your session has ended | Sign in again (back to the same page) |
| 403 | Not allowed | — |
| 404 | Not found (also for items the user may not see) | — |
| 409 | This action is not possible now | — |
| 422 | Some fields need attention (and each field shows its reason) | — |
| 503 or no network | Service unavailable | Try again |
| other | Something went wrong | Try again |

Every error shows its `requestId` as "Reference", which matches the backend log and audit log.

## 5. Server data

TanStack Query holds all server data (`app/queryClient.ts`):

- 4xx answers are never retried; other failures get two more tries.
- Query keys live in each `api.ts` (`itemKeys`, `ingestionKeys`, `adminKeys`, …). After a change
  (save, submit, approve…) the changed item is put in the cache and the lists are refreshed.
- Lists are paged as the backend pages them (`page`, `size`; 20 items per page).
- Ingestion jobs are polled every 2 seconds while any job is still active, and polling stops by
  itself when all are done.

## 6. Forms and the backend's rules

The editors check input with **the same rules and the same words as the backend**, so the user
sees the error the server would answer with, without a round trip. The server still checks
everything; a 422 answer is mapped back onto the fields.

| Rules | Frontend copy | Backend source |
|---|---|---|
| Item field values: TEXT ≤ 5000, NUMBER, DATE (ISO), CHOICE, LINK (http/https), PERSON and FILE ids | `features/types/fieldRules.ts` | `taxonomy/domain/*Rule`, `FieldValuesValidator` |
| Type definitions: snake_case unique keys, labels, choices only for choice fields, review cycle ≥ 1 | `features/admin/typeRules.ts` | `FieldDefinition`, `KnowledgeType` |
| Upload: PDF, DOCX, ODT, TXT, MD, HTML, CSV, at most 50 MB | `features/ingestion/fileRules.ts` | upload use case |
| Lifecycle buttons: which moves each status allows | `features/items/lifecycle.ts` | `knowledge/domain/*State` |

The test files for these rules reuse the backend's own test cases, so a difference shows up as a
failing test. Messages read as "Recovery time (hours) must be a number": the field label plus the
backend's reason.

## 7. The streamed answer

`POST /api/ask` answers with server-sent events: `sources` first, then many `token`, then `done`
(or `error`). The browser's `EventSource` cannot send a POST body or the token, and it reconnects
by itself, which would ask the model twice, so the app reads the stream itself:

| Piece | File | Job |
|---|---|---|
| Parser | `features/ask/sse.ts` | Splits the byte stream into events (handles events split across chunks, CRLF, comments) |
| Request | `features/ask/askStream.ts` | POSTs the question, checks each event with Zod, turns it into an action |
| State | `features/ask/askState.ts` | `idle → waiting → answering → done`, or `stopped` / `error` |
| Hook | `features/ask/useAsk.ts` | One question at a time; a new question, Stop or leaving the page cancels the request |
| Answer text | `features/ask/AnswerText.tsx` | Turns `[n]` into links to the source cards; after `done`, hides markers the answer check removed |

Things that matter here:

- The sources appear before any answer text, so the reader sees where the answer comes from.
- Screen readers hear one sentence per phase ("Found 3 sources. Writing the answer…",
  "Answer complete."), never every word.
- Effects run twice in development (React StrictMode). The question handed over from Home
  (`/ask?q=…`) is asked in an effect that is safe to repeat; a test renders in StrictMode to keep it so.
- A reverse proxy must not buffer `text/event-stream`, or the answer arrives all at once (relevant
  for Nginx in Step 18).

## 8. The mock API

`src/mocks/` is an in-memory backend written with MSW. It follows `api-contract.md` and the
backend's rules (lifecycle, field rules, revisions and 409, paging), and is used:

- by **every test** (a fresh copy per test; a test can override one route with `server.use`), and
- by **`npm run dev:mock`**, to use the app without a backend.

| Data | Contents |
|---|---|
| Types | Policy (HR), Disaster recovery (IT); departments HR, IT, Finance |
| Items | a published policy, an item in review, a draft with groups, a published item overdue for review |
| Files | one processed file; new uploads move one pipeline step per poll |
| Audit | 14 events in a hash chain, one changed afterwards, so "Verify chain" finds a break at #9 |

Words that steer the mock:

| Where | Word | Effect |
|---|---|---|
| Ask question | `invent` | the answer also cites `[9]`, which the answer check removes |
| Ask question | `crash` | the model fails after a few words (an `error` event) |
| Ask question | matching no published item | an empty `sources` event and no answer |
| File name | `fail` | the job fails at "Extract text", retries, then lands in the dead-letter queue |

## 9. Design system

- **Look:** "calm institutional": deep indigo sidebar, warm off-white pages, one teal accent.
- **Tokens:** all colours, radii and shadows are CSS variables in `src/index.css`, defined for
  light and for dark (`.dark` on `<html>`). Components use them through Tailwind
  (`bg-card`, `text-muted-foreground`, `text-brand`, `shadow-soft`, …).
- **Type:** Fraunces for page titles (`font-display`), Inter for text; both bundled with the app.
- **Dark mode:** follows the system until the user picks light or dark in the sidebar; the
  choice is kept in `localStorage` (`iokms-theme`).
- **Components:** shadcn/ui pieces live in `components/ui/` and are ours to change;
  shared pieces (`PageHeader`, `EmptyState`, `ErrorMessage`, `StatusBadge`, `TrustBadge`) keep
  pages consistent.
- **Status and trust colours** always come with a word and an icon (never colour alone).
- **Charts** (`features/admin/charts.tsx`) are plain HTML/CSS: one series in a single blue, states
  in the fixed status palette, thin marks with 4px rounded ends and 2px gaps, a tooltip on hover,
  a text summary for screen readers and a "Show as table" view.

## 10. Accessibility

- Every page has one `h1`; landmarks: sidebar `nav` "Main", `main`, labelled sections.
- Every form control has a label; errors are linked with `aria-describedby` and marked
  `aria-invalid`; required fields say "(required)" to screen readers.
- Status changes are announced through `role="status"` or `role="alert"` regions (answer
  progress, ingestion jobs, chain check).
- The file picker, the phone menu and all buttons work with the keyboard; focus is visible.
- Motion is reduced when the system asks for it.
- ESLint's jsx-a11y rules run in `npm run check`.

## 11. Testing

| Layer | Tool | Where |
|---|---|---|
| Rules and helpers | Vitest | `*.test.ts` next to the code (field rules, SSE parser, state machine, …) |
| Pages and flows | Testing Library + MSW | `*.test.tsx`; the real route tree via `renderRoute()` in `test/render.tsx` |
| Sign-in | fake `react-oidc-context` | `test/fakeAuth.ts` gives JWT-shaped tokens for alice, bob, carine and diane |
| File uploads | happy-dom | `// @vitest-environment happy-dom` at the top of the file (jsdom files cannot pass through MSW) |
| StrictMode-sensitive flows | `renderRoute(path, { strict: true })` | renders inside `<StrictMode>` like `main.tsx` |
| Full stack | Playwright (Step 19) | planned; the flows were checked by hand-written browser scripts against the real backend |

Tests find elements the way users do (role and accessible name), so they also guard accessibility.
Unhandled requests fail a test (`onUnhandledFrame: 'error'`).

## 12. Adding a feature

1. Add the request and response shapes to `docs/api-contract.md` and agree them with the backend.
2. Create `src/features/<name>/api.ts`: Zod schemas, types, query keys and hooks using `useApi()`.
3. Add the page component(s) in the same folder, built from `PageHeader`, `ErrorMessage`,
   `EmptyState` and the `ui/` components; handle loading, error and empty states.
4. Register the route in `app/routes.tsx` (with `lazy`), and a navigation entry in
   `app/AppLayout.tsx` (with `role` if only some users should see it).
5. Add the routes to the mock in `src/mocks/` so tests and `dev:mock` work.
6. Write tests next to the code; run `npm run check`.

## 13. Frontend decisions

| Decision | Reason |
|---|---|
| React + Vite single-page app, not Next.js | The backend does the work; a static app behind Nginx is simpler (plan §6) |
| Zod checks on every response and stream event | The contract is enforced at runtime, not only at compile time |
| Own SSE parser instead of `@microsoft/fetch-event-source` | Unmaintained since 2021, and re-sends the question on tab focus |
| Field and type rules copied from the backend | Same messages before and after the round trip; tests reuse the backend's cases |
| MSW mock shared by tests and `dev:mock` | One fake backend, so what the tests check is what developers click through |
| TypeScript 6.0 and ESLint 9 pinned | typescript-eslint and jsx-a11y do not support the newer majors yet |
| Fonts bundled, no outside requests | On-premises deployment; no calls to public services (spec D8) |
| Role checks only for display | The backend decides; the UI never relies on hiding as security |
