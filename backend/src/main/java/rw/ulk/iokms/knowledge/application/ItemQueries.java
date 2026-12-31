package rw.ulk.iokms.knowledge.application;

import java.util.Optional;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/**
 * Read-only item lists, with access filtered inside the query: step 4 "Filter query" of spec D2 §4.
 * It must give the same answers as {@code AccessPolicyEvaluator}.
 */
public interface ItemQueries {

  /**
   * Items the viewer may see in a list, most recently changed first: their own in every state, and
   * other people's when they have a published version, are not archived and the access policy
   * allows the viewer.
   *
   * @param status only items in this state; empty for all
   */
  ItemPage visibleTo(Viewer viewer, Optional<ItemStatus> status, Paging paging);

  /** Items waiting for review that the viewer may see and does not own, oldest change first. */
  ItemPage awaitingReview(Viewer viewer, Paging paging);

  /** The list row of one item, whoever may see it; empty when there is no such item. */
  Optional<ItemSummary> summary(ItemId id);
}
