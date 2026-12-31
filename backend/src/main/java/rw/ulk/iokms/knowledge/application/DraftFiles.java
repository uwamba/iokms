package rw.ulk.iokms.knowledge.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.shared.domain.Conflict;

/**
 * Who may add files to an item, and to which version: only its owner, only while it is a draft. A
 * file then goes through the same review as the text of that version.
 */
@Service
@Transactional(readOnly = true)
public class DraftFiles {

  private final ItemAccess access;
  private final VersionKeys keys;

  public DraftFiles(ItemAccess access, VersionKeys keys) {
    this.access = access;
    this.keys = keys;
  }

  /**
   * The draft version a file from this user is added to.
   *
   * @throws rw.ulk.iokms.shared.domain.NotFound if the user may not see the item
   * @throws rw.ulk.iokms.shared.domain.Forbidden if the user does not own it
   * @throws Conflict if it is not a draft
   */
  public DraftVersion draftFor(SignedInUser user, ItemId id) {
    KnowledgeItem item = access.loadOwn(user, id).item();
    if (item.status() != ItemStatus.DRAFT) {
      throw new Conflict("NOT_A_DRAFT", "Files can only be added while the item is a draft");
    }
    KnowledgeVersion draft =
        item.draftVersion()
            .orElseThrow(() -> new IllegalStateException("draft without a version: " + id.value()));
    return new DraftVersion(id, keys.versionId(id, draft.number()), draft.number());
  }
}
