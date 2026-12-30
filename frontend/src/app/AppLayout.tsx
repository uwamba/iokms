import {
  Building2,
  ChartColumn,
  ClipboardCheck,
  House,
  Library,
  LogOut,
  Menu,
  ScrollText,
  ShieldCheck,
  Sparkles,
  UserRound,
  X,
  type LucideIcon,
} from 'lucide-react'
import { useEffect, useState } from 'react'
import { useAuth } from 'react-oidc-context'
import { NavLink, Outlet } from 'react-router'

import { Logo } from '@/components/Logo'
import { ThemeToggle } from '@/components/ThemeToggle'
import { UserAvatar } from '@/components/UserAvatar'
import { ROLES } from '@/lib/access'
import { cn } from '@/lib/utils'

import { displayNameOf } from './auth/oidc'
import { hasRole, useViewer } from './auth/viewer'

interface NavItem {
  readonly to: string
  readonly label: string
  readonly icon: LucideIcon
  readonly end: boolean
  /** Shown only to users with this role; the backend still checks. */
  readonly role?: string
}

const NAV_GROUPS: readonly { title: string; items: readonly NavItem[] }[] = [
  {
    title: 'Workspace',
    items: [
      { to: '/', label: 'Home', icon: House, end: true },
      { to: '/ask', label: 'Ask', icon: Sparkles, end: false },
    ],
  },
  {
    title: 'Knowledge',
    items: [
      { to: '/items', label: 'Items', icon: Library, end: false },
      {
        to: '/reviews',
        label: 'Review queue',
        icon: ClipboardCheck,
        end: false,
        role: ROLES.reviewer,
      },
    ],
  },
  {
    title: 'Administration',
    items: [
      {
        to: '/admin/departments',
        label: 'Departments & types',
        icon: Building2,
        end: false,
        role: ROLES.admin,
      },
      { to: '/admin/audit', label: 'Audit log', icon: ScrollText, end: false, role: ROLES.admin },
      {
        to: '/admin/analytics',
        label: 'Analytics',
        icon: ChartColumn,
        end: false,
        role: ROLES.admin,
      },
    ],
  },
  { title: 'Account', items: [{ to: '/me', label: 'My profile', icon: UserRound, end: false }] },
]

const ROLE_ORDER = [ROLES.admin, ROLES.reviewer, ROLES.author, ROLES.reader]

function roleLine(roles: readonly string[]): string {
  const shown = ROLE_ORDER.filter((role) => roles.includes(role))
  return shown.length > 0
    ? shown.map((role) => role.charAt(0).toUpperCase() + role.slice(1)).join(' · ')
    : 'Signed in'
}

export function AppLayout() {
  const auth = useAuth()
  const viewer = useViewer()
  const name = displayNameOf(auth.user?.profile)
  const [menuOpen, setMenuOpen] = useState(false)

  useEffect(() => {
    if (!menuOpen) return
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setMenuOpen(false)
    }
    window.addEventListener('keydown', onKey)
    return () => {
      window.removeEventListener('keydown', onKey)
    }
  }, [menuOpen])

  const closeMenu = () => {
    setMenuOpen(false)
  }

  return (
    <div className="min-h-svh bg-background text-foreground">
      {/* Phone and tablet: a top bar with the menu button. */}
      <div className="sticky top-0 z-30 flex h-14 items-center gap-3 border-b bg-sidebar px-4 text-sidebar-foreground lg:hidden">
        <button
          type="button"
          aria-label="Open menu"
          aria-expanded={menuOpen}
          aria-controls="app-sidebar"
          onClick={() => {
            setMenuOpen(true)
          }}
          className="grid size-9 place-items-center rounded-lg hover:bg-sidebar-accent"
        >
          <Menu aria-hidden="true" className="size-5" />
        </button>
        <Logo inverted />
      </div>

      {menuOpen && (
        <button
          type="button"
          aria-label="Close menu"
          onClick={closeMenu}
          className="fixed inset-0 z-40 bg-indigo-950/50 backdrop-blur-sm lg:hidden"
        />
      )}

      <aside
        id="app-sidebar"
        className={cn(
          'fixed inset-y-0 left-0 z-50 flex w-72 flex-col bg-sidebar text-sidebar-foreground transition-transform duration-200',
          'lg:translate-x-0',
          menuOpen ? 'translate-x-0 shadow-2xl' : 'max-lg:invisible max-lg:-translate-x-full',
        )}
      >
        <div className="flex items-center justify-between px-5 pt-6 pb-8">
          <Logo inverted />
          <button
            type="button"
            aria-label="Close menu"
            onClick={closeMenu}
            className="grid size-8 place-items-center rounded-lg hover:bg-sidebar-accent lg:hidden"
          >
            <X aria-hidden="true" className="size-4" />
          </button>
        </div>

        <nav aria-label="Main" className="flex-1 space-y-7 overflow-y-auto px-3">
          {NAV_GROUPS.map((group) => {
            const items = group.items.filter((item) => !item.role || hasRole(viewer, item.role))
            if (items.length === 0) return null
            return (
              <div key={group.title} className="space-y-1">
                <p className="px-3 pb-1 text-[11px] font-medium tracking-wider text-sidebar-foreground/45 uppercase">
                  {group.title}
                </p>
                {items.map(({ to, label, icon: Icon, end }) => (
                  <NavLink
                    key={to}
                    to={to}
                    end={end}
                    onClick={closeMenu}
                    className={({ isActive }) =>
                      cn(
                        'group relative flex items-center gap-3 rounded-lg px-3 py-2 text-sm transition-colors outline-none',
                        'hover:bg-sidebar-accent/70 hover:text-sidebar-accent-foreground focus-visible:ring-2 focus-visible:ring-sidebar-ring',
                        isActive && 'bg-sidebar-accent font-medium text-sidebar-accent-foreground',
                      )
                    }
                  >
                    {({ isActive }) => (
                      <>
                        <span
                          aria-hidden="true"
                          className={cn(
                            'absolute top-1.5 bottom-1.5 left-0 w-1 rounded-r-full bg-sidebar-primary transition-opacity',
                            isActive ? 'opacity-100' : 'opacity-0',
                          )}
                        />
                        <Icon
                          aria-hidden="true"
                          className={cn(
                            'size-4.5',
                            isActive ? 'text-sidebar-primary' : 'text-sidebar-foreground/60',
                          )}
                        />
                        {label}
                      </>
                    )}
                  </NavLink>
                ))}
              </div>
            )
          })}
        </nav>

        <div className="space-y-3 p-3">
          <p className="flex items-center gap-2 px-3 text-xs text-sidebar-foreground/50">
            <ShieldCheck aria-hidden="true" className="size-3.5" />
            Data stays on-premises
          </p>
          <div className="flex items-center gap-3 rounded-xl bg-sidebar-accent/60 p-3">
            <UserAvatar name={name} />
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-medium text-sidebar-accent-foreground">{name}</p>
              <p className="truncate text-xs text-sidebar-foreground/60">
                {roleLine(viewer.roles)}
              </p>
            </div>
            <ThemeToggle className="text-sidebar-foreground/80 hover:bg-sidebar-accent hover:text-white" />
          </div>
          <button
            type="button"
            onClick={() => void auth.signoutRedirect()}
            className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm text-sidebar-foreground/70 transition-colors outline-none hover:bg-sidebar-accent/70 hover:text-white focus-visible:ring-2 focus-visible:ring-sidebar-ring"
          >
            <LogOut aria-hidden="true" className="size-4" />
            Sign out
          </button>
        </div>
      </aside>

      <main className="lg:pl-72">
        <div className="mx-auto max-w-6xl px-4 py-8 sm:px-6 lg:px-10 lg:py-10">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
