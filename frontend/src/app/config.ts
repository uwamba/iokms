import { createContext, useContext } from 'react'
import { z } from 'zod'

/** Settings read once at start-up from the Vite environment (VITE_*). */
export interface AppConfig {
  readonly oidcAuthority: string
  readonly oidcClientId: string
  readonly apiBaseUrl: string
}

const envSchema = z.object({
  VITE_OIDC_AUTHORITY: z.url(),
  VITE_OIDC_CLIENT_ID: z.string().min(1),
  VITE_API_BASE_URL: z.string().min(1).default('/api'),
})

export class ConfigError extends Error {
  override readonly name = 'ConfigError'
}

/** Validates the environment and fails fast with every problem listed. */
export function parseConfig(env: Record<string, unknown>): AppConfig {
  const result = envSchema.safeParse(env)
  if (!result.success) {
    const problems = result.error.issues
      .map((issue) => `${issue.path.join('.')}: ${issue.message}`)
      .join('; ')
    throw new ConfigError(`Invalid configuration: ${problems}`)
  }
  return {
    oidcAuthority: result.data.VITE_OIDC_AUTHORITY,
    oidcClientId: result.data.VITE_OIDC_CLIENT_ID,
    apiBaseUrl: result.data.VITE_API_BASE_URL.replace(/\/+$/, ''),
  }
}

export const ConfigContext = createContext<AppConfig | null>(null)

export function useConfig(): AppConfig {
  const config = useContext(ConfigContext)
  if (config === null) {
    throw new Error('useConfig must be used inside ConfigContext')
  }
  return config
}
