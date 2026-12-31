package rw.ulk.iokms.ingestion.domain;

import java.util.Objects;

/**
 * A part of a document under one heading.
 *
 * @param heading the heading, empty for text before the first heading
 * @param text the text under it
 */
public record Section(String heading, String text) {

  public Section {
    heading = Objects.requireNonNull(heading, "heading").strip();
    text = Objects.requireNonNull(text, "text").strip();
  }
}
