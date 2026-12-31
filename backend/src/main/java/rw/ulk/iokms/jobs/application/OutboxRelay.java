package rw.ulk.iokms.jobs.application;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.jobs.domain.Job;

/**
 * Moves stored jobs from the outbox to the queue (spec D5 §2).
 *
 * <p>Claiming, pushing and marking happen in one transaction. If the queue fails, the transaction
 * rolls back and the jobs stay unsent for the next batch. A job pushed just before a failure is
 * then pushed again later, which is safe because every handler is safe to repeat.
 */
@Service
public class OutboxRelay {

  static final int BATCH_SIZE = 50;

  private final UnsentJobs unsent;
  private final JobQueue queue;

  public OutboxRelay(UnsentJobs unsent, JobQueue queue) {
    this.unsent = unsent;
    this.queue = queue;
  }

  /** Sends one batch of unsent jobs; returns how many were sent. */
  @Transactional
  public int relayBatch() {
    List<Job> jobs = unsent.claim(BATCH_SIZE);
    jobs.forEach(queue::push);
    if (!jobs.isEmpty()) {
      unsent.markSent(jobs.stream().map(Job::id).toList());
    }
    return jobs.size();
  }
}
