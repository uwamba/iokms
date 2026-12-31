package rw.ulk.iokms.ingestion.domain;

import java.util.Objects;

/**
 * One piece of a document, small enough to embed and to quote as a source.
 *
 * @param position the chunk's place in the document, from 0
 * @param text the text, starting with its section heading
 */
public record Chunk(int position, String text) {

  public Chunk {
    if (position < 0) {
      throw new IllegalArgumentException("position must not be negative: " + position);
    }
    Objects.requireNonNull(text, "text");
    if (text.isBlank()) {
      throw new IllegalArgumentException("a chunk needs text");
    }
  }
}
