package rw.ulk.iokms.retrieval.domain;

import java.util.Objects;
import java.util.OptionalDouble;
import java.util.UUID;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * One chunk found for a question, with where it comes from and how well it fits.
 *
 * @param chunkId the chunk, which is also the passage's id
 * @param versionNumber the version the chunk was made from
 * @param trust the item's stored trust score; empty until the worker computed it
 * @param relevance how well it matches the question, from 0 to 1
 * @param score the rank used to order passages, from 0 to 1
 */
public record Passage(
    UUID chunkId,
    ItemId item,
    String itemTitle,
    int versionNumber,
    String text,
    OptionalDouble trust,
    double relevance,
    double score) {

  /** The trust assumed for an item whose score is not computed yet: neither good nor bad. */
  public static final double NEUTRAL_TRUST = 0.5;

  public Passage {
    Objects.requireNonNull(chunkId, "chunkId");
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(itemTitle, "itemTitle");
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(trust, "trust");
    requireUnit(relevance, "relevance");
    requireUnit(score, "score");
  }

  public Passage withRelevance(double value) {
    return new Passage(chunkId, item, itemTitle, versionNumber, text, trust, value, value);
  }

  public Passage withScore(double value) {
    return new Passage(chunkId, item, itemTitle, versionNumber, text, trust, relevance, value);
  }

  public double trustOrNeutral() {
    return trust.orElse(NEUTRAL_TRUST);
  }

  private static void requireUnit(double value, String name) {
    if (!(value >= 0.0 && value <= 1.0)) {
      throw new IllegalArgumentException(name + " must be between 0 and 1: " + value);
    }
  }
}
