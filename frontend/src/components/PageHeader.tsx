import type { ReactNode } from 'react'

interface PageHeaderProps {
  readonly title: ReactNode
  /** Small line above the title, e.g. the section. */
  readonly eyebrow?: string
  readonly description?: ReactNode
  /** Buttons on the right, e.g. "New item". */
  readonly actions?: ReactNode
}

/** The top of every page: one h1 in the display face, with optional context and actions. */
export function PageHeader({ title, eyebrow, description, actions }: PageHeaderProps) {
  return (
    <header className="flex flex-wrap items-end gap-4 pb-2">
      <div className="mr-auto min-w-0 space-y-1.5">
        {eyebrow && (
          <p className="text-xs font-medium tracking-wider text-brand uppercase">{eyebrow}</p>
        )}
        <h1 className="font-display text-3xl font-semibold tracking-tight text-foreground">
          {title}
        </h1>
        {description && <p className="max-w-2xl text-muted-foreground">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </header>
  )
}
