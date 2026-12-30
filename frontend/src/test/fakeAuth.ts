import { vi } from 'vitest'

/** The parts of react-oidc-context's AuthContextProps the app uses. */
export interface FakeAuth {
  isAuthenticated: boolean
  isLoading: boolean
  activeNavigator: string | undefined
  error: Error | undefined
  user: { access_token: string; profile: Record<string, unknown> } | null
  signinRedirect: ReturnType<typeof vi.fn>
  signoutRedirect: ReturnType<typeof vi.fn>
}

/** An unsigned JWT-shaped token: the app only reads its payload (the backend checks it). */
export function fakeJwt(claims: Record<string, unknown>): string {
  const encode = (value: unknown) =>
    btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_')
  return `${encode({ alg: 'none' })}.${encode(claims)}.signature`
}

export interface TestUser {
  readonly sub: string
  readonly name: string
  readonly username: string
  readonly roles: readonly string[]
}

export const ALICE: TestUser = {
  sub: 'u-alice',
  name: 'Alice Uwase',
  username: 'alice',
  roles: ['reader', 'author'],
}
export const BOB: TestUser = {
  sub: 'u-bob',
  name: 'Bob Mugisha',
  username: 'bob',
  roles: ['reader', 'reviewer'],
}
export const DIANE: TestUser = {
  sub: 'u-diane',
  name: 'Diane Ingabire',
  username: 'diane',
  roles: ['reader', 'admin'],
}
/** Owner of the seeded drafts in the mock database. */
export const CARINE: TestUser = {
  sub: 'u-carine',
  name: 'Carine Mukamana',
  username: 'carine',
  roles: ['reader', 'author'],
}

export function userFor(person: TestUser): NonNullable<FakeAuth['user']> {
  return {
    access_token: fakeJwt({
      sub: person.sub,
      name: person.name,
      preferred_username: person.username,
      realm_access: { roles: person.roles },
    }),
    profile: { name: person.name, preferred_username: person.username, sub: person.sub },
  }
}

let state: FakeAuth = signedIn()
let authParamsInUrl = false

function signedIn(): FakeAuth {
  return {
    isAuthenticated: true,
    isLoading: false,
    activeNavigator: undefined,
    error: undefined,
    user: userFor(ALICE),
    signinRedirect: vi.fn(() => Promise.resolve()),
    signoutRedirect: vi.fn(() => Promise.resolve()),
  }
}

/** Signs in as the given person (Alice by default). */
export function signInAs(person: TestUser): FakeAuth {
  return setAuth({ user: userFor(person) })
}

/** Resets to a signed-in user, then applies the overrides. */
export function setAuth(overrides: Partial<FakeAuth> = {}): FakeAuth {
  state = { ...signedIn(), ...overrides }
  authParamsInUrl = false
  return state
}

export function setAuthParamsInUrl(value: boolean): void {
  authParamsInUrl = value
}

/** Stand-in module for react-oidc-context (wired up in setup.ts). */
export const fakeOidcModule = {
  useAuth: () => state,
  hasAuthParams: () => authParamsInUrl,
}
