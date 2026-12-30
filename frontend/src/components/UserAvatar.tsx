import { initialsOf } from '@/lib/format'
import { cn } from '@/lib/utils'

export function UserAvatar({
  name,
  className,
}: {
  readonly name: string
  readonly className?: string
}) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        'grid size-9 shrink-0 place-items-center rounded-full bg-gradient-to-br from-teal-300 to-indigo-400 text-sm font-semibold text-indigo-950',
        className,
      )}
    >
      {initialsOf(name)}
    </span>
  )
}
