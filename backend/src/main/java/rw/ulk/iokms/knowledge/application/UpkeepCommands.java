package rw.ulk.iokms.knowledge.application;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.knowledge.domain.ReviewDecision;

/**
 * What the owner does with an item that fell due for review (spec D4 §4): confirm that it is still
 * valid, or retire it. An admin who may see the item can do the same.
 */
@Service
@Transactional
public class UpkeepCommands {

  private final ItemAccess access;
  private final KnowledgeItemRepository items;
  private final ReviewHistory history;
  private final Outbox outbox;
  private final AuditRecorder audit;

  public UpkeepCommands(
      ItemAccess access,
      KnowledgeItemRepository items,
      ReviewHistory history,
      Outbox outbox,
      AuditRecorder audit) {
    this.access = access;
    this.items = items;
    this.history = history;
    this.outbox = outbox;
    this.audit = audit;
  }

  /**
   * Publishes the due item again, unchanged, until its next review date. The confirmation counts as
   * the item's last confirmation, so its freshness is full again once the score job runs.
   *
   * @throws rw.ulk.iokms.knowledge.domain.IllegalTransition unless the item is due for review
   */
  public ItemId confirm(SignedInUser user, ItemId id) {
    KnowledgeItem item = access.loadForUpkeep(user, id).item();
    item.confirmValid();
    items.save(item);
    int live =
        item.publishedVersion()
            .orElseThrow(() -> new IllegalStateException("a due item has a published version"))
            .number();
    history.scheduleNextReview(
        item, history.record(user.id(), item, live, ReviewDecision.CONFIRMED, ""));
    outbox.add(Job.of(JobType.TRUST_REFRESH, id.value(), Map.of()));
    audit.record(user.id(), "ITEM_CONFIRMED", ItemCommands.subject(id));
    return id;
  }

  /**
   * Archives the item; it leaves search at once, because search never returns archived items.
   *
   * @throws rw.ulk.iokms.knowledge.domain.IllegalTransition unless it is published or due
   */
  public ItemId retire(SignedInUser user, ItemId id) {
    KnowledgeItem item = access.loadForUpkeep(user, id).item();
    item.retire();
    items.save(item);
    audit.record(user.id(), "ITEM_RETIRED", ItemCommands.subject(id));
    return id;
  }
}
