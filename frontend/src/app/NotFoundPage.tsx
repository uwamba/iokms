import { ArrowLeft, Compass } from 'lucide-react'
import { Link } from 'react-router'

import { Button } from '@/components/ui/button'

export function NotFoundPage() {
  return (
    <div className="flex flex-col items-center gap-5 py-16 text-center">
      <span className="grid size-16 place-items-center rounded-2xl bg-secondary text-secondary-foreground">
        <Compass aria-hidden="true" className="size-8" />
      </span>
      <p className="font-display text-6xl font-semibold text-primary/20" aria-hidden="true">
        404
      </p>
      <h1 className="font-display text-3xl font-semibold tracking-tight">Page not found</h1>
      <p className="max-w-md text-muted-foreground">This address does not match any page.</p>
      <Button asChild>
        <Link to="/">
          <ArrowLeft aria-hidden="true" />
          Go home
        </Link>
      </Button>
    </div>
  )
}
