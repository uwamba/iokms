package rw.ulk.iokms.knowledge.domain;

/** What a reviewer decided about a version (spec D2 §2). */
public enum ReviewDecision {
  APPROVED,
  SENT_BACK,
  /** The owner confirmed that a version due for review is still valid (spec D4 §4). */
  CONFIRMED
}
