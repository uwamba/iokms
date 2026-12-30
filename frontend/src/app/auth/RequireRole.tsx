import { ShieldAlert } from 'lucide-react'
import type { ReactNode } from 'react'
import { Outlet } from 'react-router'

import { EmptyState } from '@/components/EmptyState'

import { hasRole, useViewer } from './viewer'

/**
 * Hides a page from users without the role. Only a courtesy: the backend answers 403 to
 * every admin call from them anyway.
 */
export function RequireRole({
  role,
  children,
}: {
  readonly role: string
  readonly children?: ReactNode
}) {
  const viewer = useViewer()
  if (!hasRole(viewer, role)) {
    return (
      <EmptyState icon={ShieldAlert} title="Administrators only">
        This page needs the {role} role. Ask an administrator if you need access.
      </EmptyState>
    )
  }
  return children ?? <Outlet />
}
