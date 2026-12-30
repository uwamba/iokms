import type { ReactNode } from 'react'
import { Link } from 'react-router'

import { UserAvatar } from '@/components/UserAvatar'
import { formatDateTime } from '@/lib/format'

import type { ItemSummary } from './api'
import { StatusBadge } from './StatusBadge'

interface ItemTableProps {
  readonly items: readonly ItemSummary[]
  readonly caption: string
  /** Extra controls at the end of each row, e.g. review buttons. */
  readonly rowActions?: (item: ItemSummary) => ReactNode
}

const HEAD =
  'px-4 py-3 text-left text-xs font-medium tracking-wider text-muted-foreground uppercase'

export function ItemTable({ items, caption, rowActions }: ItemTableProps) {
  return (
    <div className="overflow-x-auto rounded-2xl border bg-card shadow-soft">
      <table className="w-full min-w-[44rem] text-sm">
        <caption className="sr-only">{caption}</caption>
        <thead className="border-b bg-muted/50">
          <tr>
            <th scope="col" className={HEAD}>
              Title
            </th>
            <th scope="col" className={HEAD}>
              Type
            </th>
            <th scope="col" className={HEAD}>
              Status
            </th>
            <th scope="col" className={HEAD}>
              Owner
            </th>
            <th scope="col" className={HEAD}>
              Updated
            </th>
            {rowActions && (
              <th scope="col" className={`${HEAD} text-right`}>
                Actions
              </th>
            )}
          </tr>
        </thead>
        <tbody className="divide-y">
          {items.map((item) => (
            <tr key={item.id} className="transition-colors hover:bg-muted/40">
              <td className="px-4 py-3.5 font-medium">
                <Link
                  to={`/items/${item.id}`}
                  className="underline-offset-4 hover:text-primary hover:underline"
                >
                  {item.title}
                </Link>
              </td>
              <td className="px-4 py-3.5 text-muted-foreground">{item.typeName}</td>
              <td className="px-4 py-3.5">
                <StatusBadge status={item.status} />
              </td>
              <td className="px-4 py-3.5">
                <span className="flex items-center gap-2">
                  <UserAvatar name={item.ownerName} className="size-6 text-[10px]" />
                  {item.ownerName}
                </span>
              </td>
              <td className="px-4 py-3.5 whitespace-nowrap text-muted-foreground">
                {formatDateTime(item.updatedAt)}
              </td>
              {rowActions && (
                <td className="px-4 py-3.5 text-right">
                  <div className="flex justify-end gap-2">{rowActions(item)}</div>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
