package rw.ulk.iokms.knowledge.application;

import java.time.Instant;
import java.util.List;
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
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.knowledge.domain.ReviewDecision;

/**
 * Approving and sending back items (spec D2 §2, D6 §1 Review).
 *
 * <p>Only a reviewer whom the access policy lets in may decide, never on their own item. Each
 * decision is stored in the review history and the audit log, in one transaction with the change.
 * An approval also sets the next review date from the type's review cycle.
 */
@Service
@Transactional
public class ReviewCommands {

  private final ItemAccess access;
  private final KnowledgeItemRepository items;
  private final ReviewHistory history;
  private final Outbox outbox;
  private final AuditRecorder audit;

  public ReviewCommands(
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
   * Publishes the version under review; it replaces the previous published version. The follow-up
   * job (index, score, notify) is stored in the same transaction, so it cannot be lost.
   */
  public ItemId approve(SignedInUser user, ItemId id) {
    KnowledgeItem item = access.loadForReview(user, id).item();
    int version = latestNumber(item);
    item.approve();
    items.save(item);
    Instant approvedAt = history.record(user.id(), item, version, ReviewDecision.APPROVED, "");
    history.scheduleNextReview(item, approvedAt);
    outbox.add(
        Job.of(JobType.ITEM_PUBLISHED, id.value(), Map.of("version", String.valueOf(version))));
    outbox.add(Job.of(JobType.TRUST_REFRESH, id.value(), Map.of()));
    audit.record(user.id(), "ITEM_APPROVED", ItemCommands.subject(id));
    return id;
  }

  /** Sends the version under review back to its owner as a draft, with the reviewer's comment. */
  public ItemId sendBack(SignedInUser user, ItemId id, String comment) {
    KnowledgeItem item = access.loadForReview(user, id).item();
    int version = latestNumber(item);
    item.sendBack();
    items.save(item);
    history.record(user.id(), item, version, ReviewDecision.SENT_BACK, comment);
    audit.record(user.id(), "ITEM_SENT_BACK", ItemCommands.subject(id));
    return id;
  }

  private static int latestNumber(KnowledgeItem item) {
    List<KnowledgeVersion> versions = item.versions();
    return versions.get(versions.size() - 1).number();
  }
}
