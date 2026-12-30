import { ErrorMessage } from '@/components/ErrorMessage'
import { PageHeader } from '@/components/PageHeader'
import { Badge } from '@/components/ui/badge'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { UserAvatar } from '@/components/UserAvatar'

import { useMe, type Me } from './me'

export function MePage() {
  const me = useMe()

  return (
    <section className="max-w-2xl space-y-6">
      <PageHeader
        eyebrow="Account"
        title="My profile"
        description="Who the system knows you as. Roles and clearance decide what you can do and see."
      />
      {me.isPending && <ProfileSkeleton />}
      {me.isError && <ErrorMessage error={me.error} onRetry={() => void me.refetch()} />}
      {me.isSuccess && <ProfileCard me={me.data} />}
    </section>
  )
}

function ProfileCard({ me }: { readonly me: Me }) {
  return (
    <Card className="overflow-hidden pt-0">
      <div className="h-20 bg-sidebar bg-[radial-gradient(circle_at_80%_-20%,rgba(45,212,191,0.45),transparent_55%)]" />
      <CardHeader className="-mt-14 flex items-end gap-4">
        <UserAvatar name={me.displayName} className="size-16 text-xl ring-4 ring-card" />
        <CardTitle className="pb-1 font-display text-2xl">{me.displayName}</CardTitle>
      </CardHeader>
      <CardContent>
        <dl className="grid grid-cols-[8rem_1fr] gap-x-4 gap-y-3 text-sm">
          <dt className="text-muted-foreground">Username</dt>
          <dd>{me.username}</dd>
          <dt className="text-muted-foreground">Department</dt>
          <dd>{me.department || 'Not assigned yet'}</dd>
          <dt className="text-muted-foreground">Clearance</dt>
          <dd>
            <Badge variant="outline">{me.clearance}</Badge>
          </dd>
          <dt className="text-muted-foreground">Roles</dt>
          <dd className="flex flex-wrap gap-1">
            {me.roles.length === 0 ? (
              <span className="text-muted-foreground">None</span>
            ) : (
              me.roles.map((role) => (
                <Badge key={role} variant="secondary">
                  {role}
                </Badge>
              ))
            )}
          </dd>
        </dl>
      </CardContent>
    </Card>
  )
}

function ProfileSkeleton() {
  return (
    <div role="status" aria-label="Loading profile" className="space-y-3">
      <Skeleton className="h-8 w-1/2" />
      <Skeleton className="h-4 w-full" />
      <Skeleton className="h-4 w-3/4" />
    </div>
  )
}
