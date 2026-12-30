import { Moon, Sun } from 'lucide-react'

import { setThemeChoice, useResolvedTheme } from '@/app/theme'
import { cn } from '@/lib/utils'

/** Switches between light and dark; the choice is remembered on this device. */
export function ThemeToggle({ className }: { readonly className?: string }) {
  const theme = useResolvedTheme()
  const next = theme === 'dark' ? 'light' : 'dark'
  return (
    <button
      type="button"
      onClick={() => {
        setThemeChoice(next)
      }}
      aria-label={`Switch to ${next} mode`}
      title={`Switch to ${next} mode`}
      className={cn(
        'grid size-9 place-items-center rounded-lg transition-colors outline-none focus-visible:ring-2 focus-visible:ring-sidebar-ring',
        className,
      )}
    >
      {theme === 'dark' ? (
        <Sun aria-hidden="true" className="size-4" />
      ) : (
        <Moon aria-hidden="true" className="size-4" />
      )}
    </button>
  )
}
