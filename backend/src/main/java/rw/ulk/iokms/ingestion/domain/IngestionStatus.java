package rw.ulk.iokms.ingestion.domain;

/** Where a file's ingestion job is (spec D6 "Ingestion jobs"). */
public enum IngestionStatus {
  /** Stored and waiting for a worker. */
  QUEUED,
  /** A worker is running its steps. */
  RUNNING,
  /** Its chunks are stored. */
  SUCCEEDED,
  /** The last attempt failed; another one is planned. */
  FAILED,
  /** The attempts are used up, or it can never succeed; an administrator must act. */
  DEAD_LETTER
}
