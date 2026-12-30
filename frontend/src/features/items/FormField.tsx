import type { ReactNode } from 'react'

import { Label } from '@/components/ui/label'

interface FormFieldProps {
  readonly id: string
  readonly label: string
  readonly required?: boolean
  /** The rule's words, e.g. "must be a number"; shown after the label. */
  readonly error?: string | undefined
  readonly hint?: string
  readonly children: ReactNode
}

/** Label, control, hint and error; the control gets `${id}-error` for aria-describedby. */
export function FormField({ id, label, required = false, error, hint, children }: FormFieldProps) {
  return (
    <div className="space-y-1.5">
      <Label htmlFor={id}>
        {label}
        {required && (
          <span className="text-destructive" aria-hidden="true">
            *
          </span>
        )}
        {required && <span className="sr-only">(required)</span>}
      </Label>
      {children}
      {hint && !error && <p className="text-xs text-muted-foreground">{hint}</p>}
      {error && (
        <p id={`${id}-error`} className="text-sm text-destructive">
          {label} {error}
        </p>
      )}
    </div>
  )
}
