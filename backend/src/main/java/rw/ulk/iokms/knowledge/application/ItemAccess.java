package rw.ulk.iokms.knowledge.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.application.Roles;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.AccessPolicyEvaluator;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;

/**
 * The one place that decides whether a user may see a single item (spec D2 §4).
 *
 * <p>The owner always sees their item. Anyone else needs an access policy that lets them in, and
 * then either a published item that is not archived, or, for a reviewer, an item waiting for
 * review. A missing item and a hidden one get the same {@link NotFound}, so a hidden item's
 * existence is not revealed.
 */
@Component
public class ItemAccess {

  private final KnowledgeItemRepository items;
  private final ItemPolicies policies;
  private final CurrentUserService users;
  private final AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();

  public ItemAccess(
      KnowledgeItemRepository items, ItemPolicies policies, CurrentUserService users) {
    this.items = items;
    this.policies = policies;
    this.users = users;
  }

  /** The user as access rules see them; records them on first sign-in. */
  public Viewer viewer(SignedInUser user) {
    return users.viewer(user);
  }

  /**
   * @throws NotFound when the item does not exist or the user may not see it
   */
  @Transactional(readOnly = true)
  public VisibleItem load(SignedInUser user, ItemId id) {
    VisibleItem found = find(user, id);
    if (!found.ownedByViewer() && !canSee(found)) {
      throw notFound(id);
    }
    return found;
  }

  /**
   * Like {@link #load}, but only for the item's owner.
   *
   * @throws Forbidden when the user may see the item but does not own it
   */
  @Transactional(readOnly = true)
  public VisibleItem loadOwn(SignedInUser user, ItemId id) {
    VisibleItem visible = load(user, id);
    if (!visible.ownedByViewer()) {
      throw new Forbidden("Only the owner can change this item");
    }
    return visible;
  }

  /**
   * An item a reviewer may decide on: the policy lets them in, whatever the item's state, and it is
   * not their own (four-eyes rule). The state itself is checked by the lifecycle.
   *
   * @throws Forbidden without the reviewer role, or for the reviewer's own item
   * @throws NotFound when the item does not exist or the policy keeps the reviewer out
   */
  @Transactional(readOnly = true)
  public VisibleItem loadForReview(SignedInUser user, ItemId id) {
    if (!user.hasRole(Roles.REVIEWER)) {
      throw new Forbidden("Only reviewers can review items");
    }
    VisibleItem found = find(user, id);
    if (!evaluator.canSee(found.viewer(), found.policy())) {
      throw notFound(id);
    }
    if (found.ownedByViewer()) {
      throw new Forbidden("Nobody can review their own item");
    }
    return found;
  }

  /**
   * An item its owner keeps up to date, by confirming it is still valid or retiring it; an admin
   * who may see it can do the same, for example when the owner has left.
   *
   * @throws Forbidden when the user may see the item but is neither its owner nor an admin
   * @throws NotFound when the item does not exist or the policy keeps the user out
   */
  @Transactional(readOnly = true)
  public VisibleItem loadForUpkeep(SignedInUser user, ItemId id) {
    VisibleItem found = find(user, id);
    if (found.ownedByViewer()) {
      return found;
    }
    if (!evaluator.canSee(found.viewer(), found.policy())) {
      throw notFound(id);
    }
    if (!user.hasRole(Roles.ADMIN)) {
      throw new Forbidden("Only the owner or an admin can confirm or retire this item");
    }
    return found;
  }

  private VisibleItem find(SignedInUser user, ItemId id) {
    Viewer viewer = viewer(user);
    KnowledgeItem item = items.findById(id).orElseThrow(() -> notFound(id));
    AccessPolicy policy = policies.find(id).orElseThrow(() -> notFound(id));
    return new VisibleItem(item, policy, viewer, user.hasRole(Roles.REVIEWER));
  }

  private boolean canSee(VisibleItem found) {
    KnowledgeItem item = found.item();
    boolean published = item.publishedVersion().isPresent() && item.status() != ItemStatus.ARCHIVED;
    boolean toReview = found.reviewer() && item.status() == ItemStatus.IN_REVIEW;
    return (published || toReview) && evaluator.canSee(found.viewer(), found.policy());
  }

  private static NotFound notFound(ItemId id) {
    return new NotFound("Item " + id.value());
  }
}
