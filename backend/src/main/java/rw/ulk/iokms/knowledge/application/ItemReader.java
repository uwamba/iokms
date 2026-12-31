package rw.ulk.iokms.knowledge.application;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.Roles;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;

/** Item lists and the item page: the read side of the knowledge module (D6: /api/items). */
@Service
@Transactional(readOnly = true)
public class ItemReader {

  private final ItemAccess access;
  private final ItemQueries queries;

  public ItemReader(ItemAccess access, ItemQueries queries) {
    this.access = access;
    this.queries = queries;
  }

  public ItemPage list(SignedInUser user, Optional<ItemStatus> status, Paging paging) {
    return queries.visibleTo(access.viewer(user), status, paging);
  }

  /**
   * The reviewer's queue ({@code GET /api/reviews}).
   *
   * @throws Forbidden without the reviewer role
   */
  public ItemPage awaitingReview(SignedInUser user, Paging paging) {
    if (!user.hasRole(Roles.REVIEWER)) {
      throw new Forbidden("Only reviewers have a review queue");
    }
    return queries.awaitingReview(access.viewer(user), paging);
  }

  /**
   * The item page. The draft is shown to its owner, and to reviewers while it waits for review.
   *
   * @throws NotFound when the item does not exist or the user may not see it
   */
  public ItemDetail get(SignedInUser user, ItemId id) {
    return detail(access.load(user, id));
  }

  /**
   * The item as the reviewer who just decided on it may see it, also when a send-back made it a
   * draft again: the policy still lets them in, but the draft is no longer shown.
   */
  public ItemDetail reviewed(SignedInUser user, ItemId id) {
    return detail(access.loadForReview(user, id));
  }

  /** The item as its owner, or the admin who just confirmed or retired it, may see it. */
  public ItemDetail kept(SignedInUser user, ItemId id) {
    return detail(access.loadForUpkeep(user, id));
  }

  private ItemDetail detail(VisibleItem visible) {
    KnowledgeItem item = visible.item();
    ItemSummary summary =
        queries.summary(item.id()).orElseThrow(() -> new NotFound("Item " + item.id().value()));
    return new ItemDetail(
        summary,
        item.revision(),
        visible.policy(),
        item.publishedVersion(),
        visible.showsDraft() ? item.draftVersion() : Optional.empty());
  }
}
