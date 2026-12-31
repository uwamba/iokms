package rw.ulk.iokms.audit.domain;

/** Why the audit chain is broken at an event. */
public enum BreakReason {
  /** Numbers skip or go back: an event was removed or the order changed. */
  SEQUENCE_GAP,
  /** The event does not point to the hash of the one before it. */
  BROKEN_LINK,
  /** The stored hash does not match the content: the event was edited. */
  HASH_MISMATCH
}
