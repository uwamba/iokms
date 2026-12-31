package rw.ulk.iokms.jobs.application;

import java.time.Duration;
import java.util.Optional;
import rw.ulk.iokms.jobs.domain.Job;

/**
 * The queue between the relay and the workers (spec D1 §2: Redis).
 *
 * <p>A taken job stays recorded as running until {@link #done} or {@link #deadLetter}, so a job a
 * crashed worker was running is put back by {@link #recoverUnfinished} and not lost.
 */
public interface JobQueue {

  /** Adds a job at the back of the queue. */
  void push(Job job);

  /** Takes the next job, waiting up to {@code wait} for one; empty if none came. */
  Optional<Job> take(Duration wait);

  /** Forgets a taken job: it finished, or it was pushed again for a retry. */
  void done(Job job);

  /**
   * Forgets a taken job and queues its next attempt once {@code delay} has passed (spec D3 §3:
   * retry with growing delays).
   */
  void retryLater(Job taken, Job next, Duration delay);

  /** Moves a taken job aside for a person to look at, with the reason it was given up. */
  void deadLetter(Job job, String reason);

  /** Puts every job still recorded as running back in the queue; returns how many. */
  int recoverUnfinished();
}
