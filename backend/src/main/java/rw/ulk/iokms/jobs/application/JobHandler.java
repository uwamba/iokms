package rw.ulk.iokms.jobs.application;

import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

/**
 * Runs one kind of job (Strategy). A new kind of job needs a new handler, not a change to the
 * worker.
 *
 * <p>A job can run more than once (spec D5 §2): {@link #handle} must give the same result when
 * repeated, for example by replacing what an earlier run wrote rather than adding to it.
 */
public interface JobHandler {

  JobType type();

  /** Does the work; throws to ask for a retry, or throws {@link JobRefused} to give up at once. */
  void handle(Job job);

  /**
   * Told when {@link #handle} failed (spec D3 §3: the pipeline's onFailure), for example to show it
   * to the user. Does nothing unless a handler needs it.
   *
   * @param failure what {@link #handle} threw
   * @param willRetry whether another attempt is planned; otherwise the job is dead-lettered
   */
  default void failed(Job job, RuntimeException failure, boolean willRetry) {
    // most handlers have nothing to record
  }
}
