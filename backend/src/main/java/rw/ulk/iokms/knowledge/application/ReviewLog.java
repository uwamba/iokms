package rw.ulk.iokms.knowledge.application;

import java.time.Instant;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.Review;

/** Port to the review history (the {@code review} table) and each item's next review date. */
public interface ReviewLog {

  /**
   * Stores a decision on one version.
   *
   * @throws IllegalStateException when the item has no such version
   */
  void record(Review review);

  /** Sets when the item is next due for review. */
  void scheduleNextReview(ItemId item, Instant dueAt);
}
