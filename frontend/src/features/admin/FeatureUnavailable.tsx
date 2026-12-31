import { Construction } from 'lucide-react'

import { EmptyState } from '@/components/EmptyState'

interface FeatureUnavailableProps {
  readonly feature: string
  /** e.g. "GET /api/audit", shown for administrators and developers. */
  readonly endpoint: string
  readonly requestId: string | undefined
}

export function FeatureUnavailable({ feature, endpoint, requestId }: FeatureUnavailableProps) {
  return (
    <EmptyState icon={Construction} title={`${feature} is not available on this server yet`}>
      <p>
        The backend does not offer this feature yet, so there is nothing to show. It appears here as
        soon as the server provides it.
      </p>
      <p className="mt-2 font-mono text-xs">
        {endpoint} → 404{requestId ? ` · reference ${requestId}` : ''}
      </p>
    </EmptyState>
  )
}
