package rw.ulk.iokms.jobs.application;

import java.util.List;
import java.util.UUID;
import rw.ulk.iokms.jobs.domain.Job;

/** The relay's view of the outbox: the jobs not yet sent to the queue. */
public interface UnsentJobs {

  /**
   * The oldest unsent jobs, locked for the current transaction. Rows another relay has locked are
   * skipped, so two relays never send the same job at the same time.
   */
  List<Job> claim(int limit);

  /** Records that these jobs reached the queue. */
  void markSent(List<UUID> jobIds);
}
