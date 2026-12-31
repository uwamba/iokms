package rw.ulk.iokms.jobs.adapter.in.scheduling;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobQueue;
import rw.ulk.iokms.jobs.application.JobWorker;
import rw.ulk.iokms.jobs.application.OutboxRelay;

/**
 * The worker role of the application (spec D1 §4: one image, run as API or as worker).
 *
 * <p>Only active with {@code iokms.worker.enabled=true}. On start it puts back the jobs a crashed
 * worker left running; then it relays the outbox and runs jobs until the queue is empty, on a fixed
 * delay. A failure (for example Redis being down) is logged and retried on the next round.
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "iokms.worker.enabled", havingValue = "true")
public class WorkerLoop {

  static final Duration WAIT = Duration.ofSeconds(1);

  private static final Logger LOG = LoggerFactory.getLogger(WorkerLoop.class);

  private final OutboxRelay relay;
  private final JobWorker worker;
  private final JobQueue queue;

  WorkerLoop(OutboxRelay relay, JobWorker worker, JobQueue queue) {
    this.relay = relay;
    this.worker = worker;
    this.queue = queue;
  }

  /** Puts back the jobs that were running when the last worker stopped. */
  @EventListener(ApplicationReadyEvent.class)
  public int recover() {
    int recovered = queue.recoverUnfinished();
    if (recovered > 0 && LOG.isInfoEnabled()) {
      LOG.info("Put {} unfinished jobs back in the queue", recovered);
    }
    return recovered;
  }

  /** Sends the outbox to the queue until no unsent job is left. */
  // The loop must outlive any failure, such as Redis being down, and try again next round
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  @Scheduled(fixedDelayString = "${iokms.worker.relay-delay:PT1S}")
  public void relay() {
    try {
      while (relay.relayBatch() > 0) {
        LOG.debug("Relayed a batch of jobs");
      }
    } catch (RuntimeException failure) {
      LOG.warn("Outbox relay failed; the jobs stay unsent until the next round", failure);
    }
  }

  /** Runs jobs until the queue is empty. */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  @Scheduled(fixedDelayString = "${iokms.worker.poll-delay:PT1S}")
  public void work() {
    try {
      while (worker.runOnce(WAIT)) {
        LOG.debug("Ran a job");
      }
    } catch (RuntimeException failure) {
      LOG.warn("Taking a job failed; retrying on the next round", failure);
    }
  }
}
