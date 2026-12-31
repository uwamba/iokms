package rw.ulk.iokms.knowledge.application;

import java.time.Instant;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.Review;
import rw.ulk.iokms.knowledge.domain.ReviewDecision;
import rw.ulk.iokms.shared.domain.UserId;

/** Writes review decisions and the next review date that follows an approval. */
@Component
public class ReviewHistory {

  private final ReviewLog log;
  private final ReviewSchedule schedule;

  public ReviewHistory(ReviewLog log, ReviewSchedule schedule) {
    this.log = log;
    this.schedule = schedule;
  }

  /** Records a decision on a version of the item, made now; returns when it was made. */
  public Instant record(
      UserId reviewer, KnowledgeItem item, int version, ReviewDecision decision, String comment) {
    Instant now = schedule.now();
    log.record(new Review(item.id(), version, reviewer, decision, comment, now));
    return now;
  }

  /** Sets when the item, approved at {@code approvedAt}, is due for review again. */
  public void scheduleNextReview(KnowledgeItem item, Instant approvedAt) {
    log.scheduleNextReview(item.id(), schedule.nextReview(item.typeId(), approvedAt));
  }
}
