import { Skeleton } from '@/components/ui/skeleton'

export function TableSkeleton({ label }: { readonly label: string }) {
  return (
    <div role="status" aria-label={label} className="space-y-2">
      {[0, 1, 2].map((row) => (
        <Skeleton key={row} className="h-10 w-full" />
      ))}
    </div>
  )
}
