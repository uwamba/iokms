package rw.ulk.iokms.assistant.domain;

import java.util.Objects;
import rw.ulk.iokms.trust.domain.TrustBadge;

/**
 * A passage as the model sees it: numbered, with where it comes from and how far to trust it.
 *
 * @param number its marker in the answer, {@code [number]}, counted from 1
 */
public record PromptPassage(
    int number, String itemTitle, int versionNumber, TrustBadge trust, String text) {

  /** Passages are numbered from 1, as the model cites them. */
  public static final int FIRST = 1;

  public PromptPassage {
    if (number < FIRST) {
      throw new IllegalArgumentException("number must be 1 or more: " + number);
    }
    Objects.requireNonNull(itemTitle, "itemTitle");
    Objects.requireNonNull(trust, "trust");
    Objects.requireNonNull(text, "text");
  }
}
