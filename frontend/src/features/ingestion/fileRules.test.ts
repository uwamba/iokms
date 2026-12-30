import { describe, expect, it } from 'vitest'

import { ACCEPT_ATTRIBUTE, fileViolation, formatBytes, MAX_FILE_BYTES } from './fileRules'

const file = (name: string, type = '', size = 1000) => ({ name, type, size })

describe('fileViolation', () => {
  it.each([
    file('policy.pdf', 'application/pdf'),
    file('Policy.PDF', 'application/pdf'),
    file('notes.md', 'text/markdown'),
    file('notes.md', ''),
    file('data.csv', 'application/vnd.ms-excel'),
    file('page.htm', 'text/html'),
    file('letter.docx', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'),
    file('max.txt', 'text/plain', MAX_FILE_BYTES),
  ])('accepts %o', (candidate) => {
    expect(fileViolation(candidate)).toBeUndefined()
  })

  it.each([
    file('setup.exe', 'application/x-msdownload'),
    file('README', 'text/plain'),
    file('.pdf', 'application/pdf'),
    file('fake.pdf', 'text/html'),
  ])('refuses the type of %o', (candidate) => {
    expect(fileViolation(candidate)).toBe('must be a PDF, DOCX, ODT, TXT, MD, HTML or CSV file')
  })

  it('refuses an empty file and one over 50 MB', () => {
    expect(fileViolation(file('a.txt', 'text/plain', 0))).toBe('is empty')
    expect(fileViolation(file('a.txt', 'text/plain', MAX_FILE_BYTES + 1))).toBe(
      'must be at most 50 MB',
    )
  })

  it('lists every accepted extension for the picker', () => {
    expect(ACCEPT_ATTRIBUTE).toBe('.pdf,.docx,.odt,.txt,.md,.html,.htm,.csv')
  })
})

describe('formatBytes', () => {
  it.each([
    [0, '0 B'],
    [1023, '1023 B'],
    [1024, '1 KB'],
    [1536, '1.5 KB'],
    [48_213, '47 KB'],
    [50 * 1024 * 1024, '50 MB'],
    [3 * 1024 ** 4, '3072 GB'],
  ])('%i → %s', (bytes, text) => {
    expect(formatBytes(bytes)).toBe(text)
  })
})
