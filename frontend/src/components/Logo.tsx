import { cn } from '@/lib/utils'

/** The IOKMS mark: an open book (knowledge) with a teal spark (cited answers). */
export function LogoMark({ className }: { readonly className?: string }) {
  return (
    <svg viewBox="0 0 32 32" fill="none" aria-hidden="true" className={cn('size-8', className)}>
      <rect width="32" height="32" rx="8" fill="#1e1b4b" />
      <path d="M7 10.5c2.8-1.2 5.8-1 8.5.6v12.4c-2.7-1.6-5.7-1.8-8.5-.6V10.5Z" fill="#c7d2fe" />
      <path d="M25 10.5c-2.8-1.2-5.8-1-8.5.6v12.4c2.7-1.6 5.7-1.8 8.5-.6V10.5Z" fill="#e0e7ff" />
      <circle cx="23.5" cy="7.5" r="3" fill="#2dd4bf" />
    </svg>
  )
}

export function Logo({ inverted = false }: { readonly inverted?: boolean }) {
  return (
    <span className="flex items-center gap-2.5">
      <LogoMark className="ring-1 ring-white/10" />
      <span className="leading-tight">
        <span
          className={cn(
            'block font-display text-lg font-semibold tracking-tight',
            inverted ? 'text-white' : 'text-foreground',
          )}
        >
          IOKMS
        </span>
        <span
          className={cn(
            'block text-[11px] tracking-wide uppercase',
            inverted ? 'text-sidebar-foreground/60' : 'text-muted-foreground',
          )}
        >
          Knowledge base
        </span>
      </span>
    </span>
  )
}
