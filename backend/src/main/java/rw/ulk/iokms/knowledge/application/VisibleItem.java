package rw.ulk.iokms.knowledge.application;

import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;

/**
 * An item that {@link ItemAccess} has checked the viewer may see, with its policy.
 *
 * <p>The item is the live domain object, so a use case can act on it and save it.
 *
 * @param reviewer whether the viewer has the reviewer role
 */
public record VisibleItem(
    KnowledgeItem item, AccessPolicy policy, Viewer viewer, boolean reviewer) {

  public boolean ownedByViewer() {
    return item.ownerId().equals(viewer.userId());
  }

  /** The draft is for its owner, and for a reviewer while it waits for review. */
  public boolean showsDraft() {
    return ownedByViewer() || reviewer && item.status() == ItemStatus.IN_REVIEW;
  }
}
