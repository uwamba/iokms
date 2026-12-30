import { Upload } from 'lucide-react'
import { useId, useRef, useState, type DragEvent } from 'react'

import { ApiError } from '@/api/ApiError'
import { ErrorMessage } from '@/components/ErrorMessage'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'

import { useUploadFile } from './api'
import {
  ACCEPT_ATTRIBUTE,
  ACCEPTED_LABEL,
  fileViolation,
  formatBytes,
  MAX_FILE_BYTES,
} from './fileRules'

/** Pick or drop one file, check it, then upload it; processing continues on the server. */
export function FileUpload({ itemId }: { readonly itemId: string }) {
  const inputId = useId()
  const input = useRef<HTMLInputElement>(null)
  const upload = useUploadFile(itemId)
  const [file, setFile] = useState<File | null>(null)
  const [dragging, setDragging] = useState(false)
  const [accepted, setAccepted] = useState<string | null>(null)

  const problem = file ? fileViolation(file) : undefined
  const serverReason =
    upload.error instanceof ApiError
      ? upload.error.details.find((detail) => detail.field === 'file')?.reason
      : undefined
  const reason = problem ?? serverReason

  const choose = (chosen: File | null | undefined) => {
    setFile(chosen ?? null)
    setAccepted(null)
    upload.reset()
  }

  const onDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault()
    setDragging(false)
    choose(event.dataTransfer.files[0])
  }

  const send = () => {
    if (!file || problem) return
    upload.mutate(file, {
      onSuccess: (result) => {
        setAccepted(result.fileName)
        setFile(null)
        if (input.current) input.current.value = ''
      },
    })
  }

  return (
    <div className="space-y-3">
      <div
        onDragOver={(event) => {
          event.preventDefault()
          setDragging(true)
        }}
        onDragLeave={() => {
          setDragging(false)
        }}
        onDrop={onDrop}
        className={cn(
          'flex flex-col items-center gap-2 rounded-lg border-2 border-dashed p-6 text-center text-sm',
          // The input is visually hidden, so its keyboard focus is shown on the zone.
          'has-[input:focus-visible]:ring-[3px] has-[input:focus-visible]:ring-ring/50',
          dragging ? 'border-primary bg-accent' : 'border-input',
        )}
      >
        <Upload aria-hidden="true" className="size-6 text-muted-foreground" />
        <label
          htmlFor={inputId}
          className="cursor-pointer font-medium underline-offset-4 hover:underline"
        >
          Choose a file or drop it here
        </label>
        <input
          ref={input}
          id={inputId}
          type="file"
          accept={ACCEPT_ATTRIBUTE}
          className="sr-only"
          aria-describedby={`${inputId}-hint${reason ? ` ${inputId}-error` : ''}`}
          aria-invalid={reason ? true : undefined}
          onChange={(event) => {
            choose(event.target.files?.[0])
          }}
        />
        <p id={`${inputId}-hint`} className="text-xs text-muted-foreground">
          {ACCEPTED_LABEL}, at most {formatBytes(MAX_FILE_BYTES)}
        </p>
      </div>

      {file && (
        <p className="text-sm">
          Selected: <span className="font-medium">{file.name}</span> ({formatBytes(file.size)})
        </p>
      )}
      {reason && (
        <p id={`${inputId}-error`} className="text-sm text-destructive">
          {file?.name ?? 'The file'} {reason}
        </p>
      )}
      {upload.isError && !serverReason && <ErrorMessage error={upload.error} onRetry={send} />}
      {accepted && (
        <p role="status" className="text-sm text-emerald-800">
          {accepted} was uploaded. Processing has started; its progress is shown below.
        </p>
      )}

      <Button onClick={send} disabled={!file || Boolean(problem) || upload.isPending}>
        {upload.isPending ? 'Uploading…' : 'Upload'}
      </Button>
    </div>
  )
}
