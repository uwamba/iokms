package rw.ulk.iokms.ingestion.application;

import java.util.Objects;
import rw.ulk.iokms.ingestion.domain.Chunk;
import rw.ulk.iokms.ingestion.domain.Vector;

/** A chunk with its vector, ready to store. */
public record IndexEntry(Chunk chunk, Vector vector) {

  public IndexEntry {
    Objects.requireNonNull(chunk, "chunk");
    Objects.requireNonNull(vector, "vector");
  }
}
