import { BookOpenText, ExternalLink } from 'lucide-react'
import { useId, useState } from 'react'

import { ErrorMessage } from '@/components/ErrorMessage'
import { Skeleton } from '@/components/ui/skeleton'
import { Button } from '@/components/ui/button'
import { plural } from '@/lib/format'

import { useFilePassages, type IngestionJob } from './api'
import { useOpenFile } from './openFile'

/**
 * A document seen two ways: the original file (Open), and the knowledge the pipeline made of it
 * (Read as knowledge: the passages the assistant searches and cites).
 */
export function DocumentActions({ job }: { readonly job: IngestionJob }) {
  const panelId = useId()
  const [reading, setReading] = useState(false)
  const [openError, setOpenError] = useState<unknown>(null)
  const openFile = useOpenFile()
  const passages = useFilePassages(job.fileId, reading)
  const { fileId } = job
  if (!fileId) return null

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap gap-2">
        <Button
          size="sm"
          variant="outline"
          onClick={() => {
            setOpenError(null)
            openFile(fileId, job.fileName).catch((error: unknown) => {
              setOpenError(error)
            })
          }}
        >
          <ExternalLink aria-hidden="true" />
          Open
          <span className="sr-only"> {job.fileName}</span>
        </Button>
        <Button
          size="sm"
          variant={reading ? 'secondary' : 'outline'}
          aria-expanded={reading}
          aria-controls={panelId}
          onClick={() => {
            setReading((value) => !value)
          }}
        >
          <BookOpenText aria-hidden="true" />
          {reading ? 'Hide knowledge' : 'Read as knowledge'}
          <span className="sr-only"> from {job.fileName}</span>
        </Button>
      </div>
      {openError !== null && <ErrorMessage error={openError} />}
      {reading && (
        <div id={panelId} className="space-y-3 rounded-xl border bg-card p-4">
          {passages.isPending && (
            <div role="status" aria-label="Loading passages" className="space-y-2">
              <Skeleton className="h-4 w-3/4" />
              <Skeleton className="h-4 w-full" />
            </div>
          )}
          {passages.isError && (
            <ErrorMessage error={passages.error} onRetry={() => void passages.refetch()} />
          )}
          {passages.isSuccess &&
            (passages.data.length === 0 ? (
              <p className="text-sm text-muted-foreground">
                No passages yet. They appear once the file has been split (step “Split into
                passages”).
              </p>
            ) : (
              <>
                <p className="text-xs text-muted-foreground">
                  {plural(passages.data.length, 'passage')} extracted from {job.fileName}. This is
                  the text the assistant searches and cites.
                </p>
                <ol aria-label={`Passages from ${job.fileName}`} className="space-y-3">
                  {passages.data.map((passage) => (
                    <li key={passage.index} className="rounded-lg bg-muted/60 px-4 py-3 text-sm">
                      <p className="mb-1 text-xs font-medium text-muted-foreground">
                        Passage {passage.index + 1}
                        {passage.heading ? ` · ${passage.heading}` : ''}
                      </p>
                      <p className="leading-relaxed whitespace-pre-wrap">{passage.text}</p>
                    </li>
                  ))}
                </ol>
              </>
            ))}
        </div>
      )}
    </div>
  )
}
