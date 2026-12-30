import { hasRole, useViewer } from '@/app/auth/viewer'
import { ErrorMessage } from '@/components/ErrorMessage'
import { TableSkeleton } from '@/components/TableSkeleton'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { ROLES } from '@/lib/access'

import type { ItemStatus } from '../items/api'
import { useItemIngestions } from './api'
import { FileUpload } from './FileUpload'
import { IngestionStatus } from './IngestionStatus'

interface FilesSectionProps {
  readonly itemId: string
  readonly status: ItemStatus
}

/** The item's files and their processing jobs (spec D4 §3); upload for authors. */
export function FilesSection({ itemId, status }: FilesSectionProps) {
  const viewer = useViewer()
  const jobs = useItemIngestions(itemId)
  const canUpload = hasRole(viewer, ROLES.author) && status !== 'ARCHIVED'

  return (
    <Card>
      <CardHeader>
        <CardTitle>
          <h2>Files</h2>
        </CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        {canUpload && <FileUpload itemId={itemId} />}
        {jobs.isPending && <TableSkeleton label="Loading files" />}
        {jobs.isError && <ErrorMessage error={jobs.error} onRetry={() => void jobs.refetch()} />}
        {jobs.isSuccess &&
          (jobs.data.length === 0 ? (
            <p className="text-sm text-muted-foreground">No files yet.</p>
          ) : (
            <ul aria-label="Uploaded files" className="space-y-3">
              {jobs.data.map((job) => (
                <IngestionStatus key={job.id} job={job} />
              ))}
            </ul>
          ))}
      </CardContent>
    </Card>
  )
}
