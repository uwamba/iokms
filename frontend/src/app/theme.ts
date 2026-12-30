import { useSyncExternalStore } from 'react'

/** The user's choice; 'system' follows the operating system's light or dark setting. */
export type ThemeChoice = 'light' | 'dark' | 'system'

export const THEME_STORAGE_KEY = 'iokms-theme'

const listeners = new Set<() => void>()
const darkQuery = () => window.matchMedia('(prefers-color-scheme: dark)')

export function readThemeChoice(): ThemeChoice {
  try {
    const stored = localStorage.getItem(THEME_STORAGE_KEY)
    return stored === 'light' || stored === 'dark' ? stored : 'system'
  } catch {
    return 'system' // storage can be blocked; the app still works
  }
}

export function resolvedTheme(choice: ThemeChoice = readThemeChoice()): 'light' | 'dark' {
  if (choice !== 'system') return choice
  return darkQuery().matches ? 'dark' : 'light'
}

/** Puts the class Tailwind's dark variant reads on <html>. */
export function applyTheme(): void {
  document.documentElement.classList.toggle('dark', resolvedTheme() === 'dark')
}

export function setThemeChoice(choice: ThemeChoice): void {
  try {
    if (choice === 'system') localStorage.removeItem(THEME_STORAGE_KEY)
    else localStorage.setItem(THEME_STORAGE_KEY, choice)
  } catch {
    // Not remembered, but still applied for this visit.
  }
  applyTheme()
  listeners.forEach((listener) => {
    listener()
  })
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener)
  const query = darkQuery()
  const onSystemChange = () => {
    applyTheme()
    listener()
  }
  query.addEventListener('change', onSystemChange)
  return () => {
    listeners.delete(listener)
    query.removeEventListener('change', onSystemChange)
  }
}

/** The theme in effect now, re-rendering when the user or the system changes it. */
export function useResolvedTheme(): 'light' | 'dark' {
  return useSyncExternalStore(subscribe, () => resolvedTheme())
}
