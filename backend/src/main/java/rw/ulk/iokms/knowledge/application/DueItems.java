package rw.ulk.iokms.knowledge.application;

import java.time.Instant;
import java.util.List;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Finds the items the nightly review check works on (spec D4 §4, step 2: find due items). */
public interface DueItems {

  /** Published items whose review date is at or before {@code now}, the longest overdue first. */
  List<ItemId> fallenDue(Instant now);

  /** Items already flagged as due for review, whose freshness keeps falling until confirmed. */
  List<ItemId> stillDue();
}
