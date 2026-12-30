import type { RouteObject } from 'react-router'

import { ROLES } from '@/lib/access'

import { AppLayout } from './AppLayout'
import { RequireAuth } from './auth/RequireAuth'
import { RequireRole } from './auth/RequireRole'
import { HomePage } from './HomePage'
import { NotFoundPage } from './NotFoundPage'

// Feature pages load on first visit, so the first screen stays small.
export const routes: RouteObject[] = [
  {
    element: (
      <RequireAuth>
        <AppLayout />
      </RequireAuth>
    ),
    children: [
      { index: true, element: <HomePage /> },
      {
        path: 'me',
        lazy: async () => ({ Component: (await import('@/features/me/MePage')).MePage }),
      },
      {
        path: 'ask',
        lazy: async () => ({ Component: (await import('@/features/ask/AskPage')).AskPage }),
      },
      {
        path: 'items',
        lazy: async () => ({
          Component: (await import('@/features/items/ItemListPage')).ItemListPage,
        }),
      },
      {
        path: 'items/new',
        lazy: async () => ({
          Component: (await import('@/features/items/ItemEditorPage')).NewItemPage,
        }),
      },
      {
        path: 'items/:id',
        lazy: async () => ({
          Component: (await import('@/features/items/ItemDetailPage')).ItemDetailPage,
        }),
      },
      {
        path: 'items/:id/edit',
        lazy: async () => ({
          Component: (await import('@/features/items/ItemEditorPage')).EditItemPage,
        }),
      },
      {
        path: 'reviews',
        lazy: async () => ({
          Component: (await import('@/features/review/ReviewQueuePage')).ReviewQueuePage,
        }),
      },
      {
        path: 'admin',
        element: <RequireRole role={ROLES.admin} />,
        children: [
          {
            path: 'departments',
            lazy: async () => ({
              Component: (await import('@/features/admin/DepartmentsPage')).DepartmentsPage,
            }),
          },
          {
            path: 'departments/:departmentId/types/new',
            lazy: async () => ({
              Component: (await import('@/features/admin/TypeEditorPage')).NewTypePage,
            }),
          },
          {
            path: 'types/:typeId',
            lazy: async () => ({
              Component: (await import('@/features/admin/TypeEditorPage')).EditTypePage,
            }),
          },
          {
            path: 'audit',
            lazy: async () => ({
              Component: (await import('@/features/admin/AuditPage')).AuditPage,
            }),
          },
          {
            path: 'analytics',
            lazy: async () => ({
              Component: (await import('@/features/admin/AnalyticsPage')).AnalyticsPage,
            }),
          },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]
