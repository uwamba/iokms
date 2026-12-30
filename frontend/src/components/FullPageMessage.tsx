import type { ReactNode } from 'react'

import { LogoMark } from './Logo'

/** The branded screen shown before the app shell, e.g. while signing in. */
export function FullPageMessage({ children }: { readonly children: ReactNode }) {
  return (
    <div className="relative flex min-h-svh items-center justify-center overflow-hidden bg-sidebar p-6 text-sidebar-foreground">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-32 -right-24 size-96 rounded-full bg-teal-400/20 blur-3xl"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -bottom-40 -left-24 size-96 rounded-full bg-indigo-500/25 blur-3xl"
      />
      <div className="relative flex w-full max-w-sm flex-col items-center gap-6 rounded-3xl bg-white/5 p-8 text-center ring-1 ring-white/10 backdrop-blur">
        <LogoMark className="size-14" />
        <div className="space-y-1">
          <p className="font-display text-2xl font-semibold text-white">IOKMS</p>
          <p className="text-sm text-sidebar-foreground/70">Knowledge with cited answers</p>
        </div>
        <div className="w-full [&_button]:bg-white [&_button]:text-indigo-950">{children}</div>
      </div>
    </div>
  )
}
