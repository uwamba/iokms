package rw.ulk.iokms.knowledge.domain;

/** The five lifecycle states of a knowledge item (spec D2 §2). Stored by name. */
public enum ItemStatus {
  DRAFT,
  IN_REVIEW,
  PUBLISHED,
  DUE_FOR_REVIEW,
  ARCHIVED
}
