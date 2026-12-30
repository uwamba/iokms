import { AlertTriangle } from 'lucide-react'
import { useAuth } from 'react-oidc-context'

import { signInHere } from '@/app/auth/returnTo'
import { Button } from '@/components/ui/button'

import { describeError } from './describeError'

interface ErrorMessageProps {
  readonly error: unknown
  readonly onRetry?: () => void
}

/** The one place the app shows an error to the user. */
export function ErrorMessage({ error, onRetry }: ErrorMessageProps) {
  const auth = useAuth()
  const { title, message, requestId, action } = describeError(error)

  return (
    <div
      role="alert"
      className="flex gap-3 rounded-lg border border-destructive/30 bg-destructive/5 p-4"
    >
      <AlertTriangle className="mt-0.5 size-5 shrink-0 text-destructive" aria-hidden="true" />
      <div className="space-y-2">
        <p className="font-medium">{title}</p>
        <p className="text-sm text-muted-foreground">{message}</p>
        {requestId && (
          <p className="text-xs text-muted-foreground">
            Reference: <code>{requestId}</code>
          </p>
        )}
        {action === 'signin' && (
          <Button size="sm" onClick={() => void signInHere(auth)}>
            Sign in again
          </Button>
        )}
        {action === 'retry' && onRetry && (
          <Button size="sm" variant="outline" onClick={onRetry}>
            Try again
          </Button>
        )}
      </div>
    </div>
  )
}
