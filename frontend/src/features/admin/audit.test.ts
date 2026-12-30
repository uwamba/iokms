import { describe, expect, it } from 'vitest'

import { createAuditLog, verifyChain } from '@/mocks/admin'

import { describeChainCheck } from './describeChainCheck'

describe('describeChainCheck', () => {
  it('says the chain is intact with the number of events', () => {
    expect(
      describeChainCheck({ eventsChecked: 14, intact: true, firstBreakAt: 0, reason: null }),
    ).toEqual({
      intact: true,
      title: 'Chain intact',
      text: 'All 14 events verified. No event was changed, removed or reordered.',
    })
  })

  it.each([
    ['HASH_MISMATCH', /Event #9 was changed after it was written/],
    ['BROKEN_LINK', /Event #9 does not point to the event before it/],
    ['SEQUENCE_GAP', /The numbering jumps at event #9/],
  ] as const)('explains a %s break in plain words', (reason, text) => {
    const description = describeChainCheck({
      eventsChecked: 9,
      intact: false,
      firstBreakAt: 9,
      reason,
    })
    expect(description.title).toBe('Chain broken at event #9')
    expect(description.text).toMatch(text)
    expect(description.text).toMatch(/off-site backup/)
  })
})

describe('mock chain verifier (same three checks as the domain ChainVerifier)', () => {
  it('passes an untouched log', () => {
    expect(verifyChain(createAuditLog(null))).toEqual({
      eventsChecked: 14,
      intact: true,
      firstBreakAt: 0,
      reason: null,
    })
  })

  it('reports a changed event at the first break', () => {
    expect(verifyChain(createAuditLog(9))).toMatchObject({
      firstBreakAt: 9,
      reason: 'HASH_MISMATCH',
    })
  })

  it('reports a removed event as a gap, and a reordered one as a broken link', () => {
    const removed = createAuditLog(null).filter((event) => event.sequence !== 5)
    expect(verifyChain(removed)).toMatchObject({ firstBreakAt: 6, reason: 'SEQUENCE_GAP' })

    const relinked = createAuditLog(null)
    const sixth = relinked[5]
    if (sixth) sixth.prevHash = 'ffffffff'
    expect(verifyChain(relinked)).toMatchObject({ firstBreakAt: 6, reason: 'BROKEN_LINK' })
  })
})
