package rw.ulk.iokms.jobs.application;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

/**
 * Takes jobs from the queue and runs each with the handler for its type.
 *
 * <p>A failed job is retried after a growing delay until it has had {@link #MAX_ATTEMPTS} attempts,
 * then moved to the dead-letter list with the reason. A job with no handler, or one its handler
 * refuses ({@link JobRefused}), goes there at once.
 */
@Service
public class JobWorker {

  public static final int MAX_ATTEMPTS = 3;
  static final Duration FIRST_DELAY = Duration.ofSeconds(10);
  static final int DELAY_FACTOR = 3;

  private static final Logger LOG = LoggerFactory.getLogger(JobWorker.class);

  private final JobQueue queue;
  private final Map<JobType, JobHandler> handlers;

  public JobWorker(JobQueue queue, List<JobHandler> handlers) {
    this.queue = queue;
    this.handlers =
        Map.copyOf(
            handlers.stream()
                .collect(
                    Collectors.toMap(
                        JobHandler::type,
                        Function.identity(),
                        (first, second) -> {
                          throw new IllegalStateException("two handlers for " + first.type());
                        })));
  }

  /** Runs the next job, waiting up to {@code wait}; returns false if no job came. */
  public boolean runOnce(Duration wait) {
    Optional<Job> next = queue.take(wait);
    next.ifPresent(this::run);
    return next.isPresent();
  }

  // Any failure of a handler must end in a retry or a dead letter, never in a lost job
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void run(Job job) {
    JobHandler handler = handlers.get(job.type());
    if (handler == null) {
      queue.deadLetter(job, "no handler for " + job.type());
      return;
    }
    try {
      handler.handle(job);
      queue.done(job);
    } catch (JobRefused refusal) {
      tell(handler, job, refusal, false);
      queue.deadLetter(job, refusal.getMessage());
    } catch (RuntimeException failure) {
      failed(handler, job, failure);
    }
  }

  private void failed(JobHandler handler, Job job, RuntimeException failure) {
    if (LOG.isWarnEnabled()) {
      LOG.warn("Job {} {} failed on attempt {}", job.type(), job.id(), job.attempt(), failure);
    }
    boolean willRetry = job.attempt() < MAX_ATTEMPTS;
    tell(handler, job, failure, willRetry);
    if (willRetry) {
      queue.retryLater(job, job.nextAttempt(), delayAfter(job.attempt()));
    } else {
      queue.deadLetter(job, String.valueOf(failure));
    }
  }

  /** Tells the handler; its own failure must not stop the job from being retried or set aside. */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static void tell(
      JobHandler handler, Job job, RuntimeException failure, boolean willRetry) {
    try {
      handler.failed(job, failure, willRetry);
    } catch (RuntimeException e) {
      if (LOG.isErrorEnabled()) {
        LOG.error("Handler for {} could not record the failure of job {}", job.type(), job.id(), e);
      }
    }
  }

  /** 10 seconds after the first failure, then three times longer after each one. */
  static Duration delayAfter(int failedAttempt) {
    return FIRST_DELAY.multipliedBy((long) Math.pow(DELAY_FACTOR, failedAttempt - 1));
  }
}
