/**
 * The limits the backend applies to an upload (docs/api-contract.md). Checked here first so
 * the user is told at once; the server still decides and answers 422 for field "file".
 */

export const MAX_FILE_BYTES = 50 * 1024 * 1024

/** Extensions the parser (Apache Tika) is set up for, with their usual media types. */
export const ACCEPTED_TYPES: Readonly<Record<string, readonly string[]>> = {
  pdf: ['application/pdf'],
  docx: ['application/vnd.openxmlformats-officedocument.wordprocessingml.document'],
  odt: ['application/vnd.oasis.opendocument.text'],
  txt: ['text/plain'],
  md: ['text/markdown', 'text/x-markdown', 'text/plain'],
  html: ['text/html'],
  htm: ['text/html'],
  csv: ['text/csv', 'application/vnd.ms-excel', 'text/plain'],
}

/** For the file picker's `accept` attribute. */
export const ACCEPT_ATTRIBUTE = Object.keys(ACCEPTED_TYPES)
  .map((extension) => `.${extension}`)
  .join(',')

export const ACCEPTED_LABEL = 'PDF, DOCX, ODT, TXT, MD, HTML or CSV'

function extensionOf(name: string): string {
  const dot = name.lastIndexOf('.')
  return dot > 0 ? name.slice(dot + 1).toLowerCase() : ''
}

/** The reason a file is refused, or undefined when it may be uploaded. */
export function fileViolation(file: Pick<File, 'name' | 'size' | 'type'>): string | undefined {
  const allowedTypes = ACCEPTED_TYPES[extensionOf(file.name)]
  // Browsers often leave the type empty; then the extension decides.
  if (!allowedTypes || (file.type !== '' && !allowedTypes.includes(file.type))) {
    return `must be a ${ACCEPTED_LABEL} file`
  }
  if (file.size === 0) {
    return 'is empty'
  }
  if (file.size > MAX_FILE_BYTES) {
    return `must be at most ${formatBytes(MAX_FILE_BYTES)}`
  }
  return undefined
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  const units = ['KB', 'MB', 'GB']
  let value = bytes / 1024
  let unit = 0
  while (value >= 1024 && unit < units.length - 1) {
    value /= 1024
    unit += 1
  }
  return `${value >= 10 || Number.isInteger(value) ? Math.round(value) : value.toFixed(1)} ${units[unit] ?? 'GB'}`
}
