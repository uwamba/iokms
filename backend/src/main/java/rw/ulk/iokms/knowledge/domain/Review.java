package rw.ulk.iokms.knowledge.domain;

import java.time.Instant;
import java.util.Objects;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * One reviewer's decision on one version of an item; kept as the item's review history.
 *
 * @param comment why, mostly for a send-back; empty when none was given
 */
public record Review(
    ItemId item,
    int versionNumber,
    UserId reviewer,
    ReviewDecision decision,
    String comment,
    Instant decidedAt) {

  public Review {
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(reviewer, "reviewer");
    Objects.requireNonNull(decision, "decision");
    Objects.requireNonNull(decidedAt, "decidedAt");
    if (versionNumber < KnowledgeVersion.FIRST_NUMBER) {
      throw new IllegalArgumentException("versionNumber must be at least 1: " + versionNumber);
    }
    comment = comment == null ? "" : comment.strip();
  }
}
