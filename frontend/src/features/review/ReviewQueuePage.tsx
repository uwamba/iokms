import { PartyPopper } from 'lucide-react'

import { useViewer } from '@/app/auth/viewer'
import { EmptyState } from '@/components/EmptyState'
import { ErrorMessage } from '@/components/ErrorMessage'
import { PageHeader } from '@/components/PageHeader'
import { TableSkeleton } from '@/components/TableSkeleton'

import { useItemTransition, useReviews } from '../items/api'
import { ItemTable } from '../items/ItemTable'
import { availableActions } from '../items/lifecycle'
import { TransitionButtons } from '../items/TransitionButtons'

/** GET /api/reviews: items waiting for this reviewer (spec D6 §1, Review). */
export function ReviewQueuePage() {
  const viewer = useViewer()
  const reviews = useReviews()
  const transition = useItemTransition()

  return (
    <section className="space-y-6">
      <PageHeader
        eyebrow="Knowledge"
        title="Review queue"
        description="Drafts waiting for a second pair of eyes before they go live."
      />
      {transition.isError && <ErrorMessage error={transition.error} />}
      {reviews.isPending && <TableSkeleton label="Loading review queue" />}
      {reviews.isError && (
        <ErrorMessage error={reviews.error} onRetry={() => void reviews.refetch()} />
      )}
      {reviews.isSuccess &&
        (reviews.data.items.length === 0 ? (
          <EmptyState icon={PartyPopper} title="Nothing is waiting for review.">
            You are all caught up. New submissions will appear here.
          </EmptyState>
        ) : (
          <ItemTable
            items={reviews.data.items}
            caption="Items waiting for review"
            rowActions={(item) => (
              <TransitionButtons
                actions={availableActions(item, viewer)}
                pending={transition.isPending}
                itemTitle={item.title}
                onTransition={(action) => {
                  transition.mutate({ id: item.id, action })
                }}
              />
            )}
          />
        ))}
    </section>
  )
}
