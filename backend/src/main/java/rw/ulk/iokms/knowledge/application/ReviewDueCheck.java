package rw.ulk.iokms.knowledge.application;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.notification.application.Notification;
import rw.ulk.iokms.notification.application.NotificationKind;
import rw.ulk.iokms.notification.application.Notifier;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * Flags one item as due for review (spec D4 §4, steps 3 and 4). Each item is its own transaction,
 * so one that fails does not hold back the others.
 */
@Service
public class ReviewDueCheck {

  /** The audit log's actor for what the system does on its own. */
  public static final UserId SYSTEM = new UserId("system");

  private final KnowledgeItemRepository items;
  private final Outbox outbox;
  private final AuditRecorder audit;
  private final Notifier notifier;

  public ReviewDueCheck(
      KnowledgeItemRepository items, Outbox outbox, AuditRecorder audit, Notifier notifier) {
    this.items = items;
    this.outbox = outbox;
    this.audit = audit;
    this.notifier = notifier;
  }

  /**
   * Flags the item, queues its new score and tells its owner, all or nothing. An item that is no
   * longer published, for example because it was flagged already or edited meanwhile, is left
   * alone, so running the check twice flags and notifies once.
   *
   * @return whether the item was flagged now
   */
  @Transactional
  public boolean flag(ItemId id) {
    KnowledgeItem item = items.findById(id).orElse(null);
    if (item == null || item.status() != ItemStatus.PUBLISHED) {
      return false;
    }
    item.markDue();
    items.save(item);
    outbox.add(Job.of(JobType.TRUST_REFRESH, id.value(), Map.of()));
    audit.record(SYSTEM, "ITEM_MARKED_DUE", ItemCommands.subject(id));
    notifier.send(
        new Notification(item.ownerId(), NotificationKind.REVIEW_DUE, id.value(), reminder(item)));
    return true;
  }

  /** Queues a new score for each item, whose freshness falls a little more every day it is due. */
  @Transactional
  public void rescore(List<ItemId> ids) {
    ids.forEach(id -> outbox.add(Job.of(JobType.TRUST_REFRESH, id.value(), Map.of())));
  }

  static String reminder(KnowledgeItem item) {
    return "\""
        + item.title()
        + "\" is due for review. Confirm that it is still valid, or retire it.";
  }
}
