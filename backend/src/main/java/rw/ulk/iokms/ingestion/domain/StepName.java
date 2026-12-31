package rw.ulk.iokms.ingestion.domain;

/** The pipeline's steps, in the order they run (spec D3 §3). */
public enum StepName {
  /** Load the original. */
  FETCH,
  /** Extract the text, keeping headings. */
  PARSE,
  /** Check the document is safe and within limits. */
  SCREEN,
  /** Split by section, then paragraph, with overlap. */
  CHUNK,
  /** Make one vector per chunk on the local model. */
  EMBED,
  /** Store the chunks with their vectors and access copy. */
  INDEX
}
