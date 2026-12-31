package rw.ulk.iokms.jobs.domain;

/** The kinds of background work. Each kind has exactly one handler in the worker. */
public enum JobType {
  /** A version was published: index it, score it, notify (spec D3 §3, D4). */
  ITEM_PUBLISHED,

  /** A published item's access policy changed: update the access copy on its chunks (D5 §1). */
  ITEM_ACCESS_CHANGED,

  /** A file was added to an item: fetch, parse, screen, chunk, embed and index it (D3 §3). */
  FILE_UPLOADED,

  /** An item changed in a way that can change its trust score: compute and store it (D7 §3). */
  TRUST_REFRESH,

  /** The nightly check: flag items whose review date has passed and tell their owners (D4 §4). */
  NIGHTLY_REVIEW
}
