package rw.ulk.iokms.trust.application;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Queues a score for every published item that has none, such as items published before 14a. */
@Service
public class TrustBackfill {

  private final TrustScores scores;
  private final Outbox outbox;

  public TrustBackfill(TrustScores scores, Outbox outbox) {
    this.scores = scores;
    this.outbox = outbox;
  }

  /** Returns how many items were queued. */
  @Transactional
  public int queueMissing() {
    List<ItemId> missing = scores.unscoredPublished();
    missing.forEach(item -> outbox.add(Job.of(JobType.TRUST_REFRESH, item.value(), Map.of())));
    return missing.size();
  }
}
