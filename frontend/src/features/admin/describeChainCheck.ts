import type { ChainCheck } from './api'

export interface ChainCheckDescription {
  readonly intact: boolean
  readonly title: string
  readonly text: string
}

/** The verifier's answer (spec D5 §5) in plain words for an administrator. */
export function describeChainCheck(check: ChainCheck): ChainCheckDescription {
  if (check.intact) {
    return {
      intact: true,
      title: 'Chain intact',
      text: `All ${check.eventsChecked} events verified. No event was changed, removed or reordered.`,
    }
  }
  const at = check.firstBreakAt
  const cause = {
    HASH_MISMATCH: `Event #${at} was changed after it was written: its content no longer matches its hash.`,
    BROKEN_LINK: `Event #${at} does not point to the event before it: an event was removed, inserted or reordered.`,
    SEQUENCE_GAP: `The numbering jumps at event #${at}: one or more events are missing.`,
  }[check.reason ?? 'HASH_MISMATCH']
  return {
    intact: false,
    title: `Chain broken at event #${at}`,
    text: `${cause} Every event after it is suspect. Compare with the off-site backup of the log and investigate.`,
  }
}
