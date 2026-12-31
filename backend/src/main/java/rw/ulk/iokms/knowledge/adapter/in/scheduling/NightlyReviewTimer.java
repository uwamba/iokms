package rw.ulk.iokms.knowledge.adapter.in.scheduling;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobQueue;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

/**
 * Puts the nightly review check on the queue (spec D4 §4, step 1), so it runs like any other job:
 * retried when it fails, dead-lettered when it keeps failing.
 */
@Component
@ConditionalOnProperty(name = "iokms.worker.enabled", havingValue = "true")
public class NightlyReviewTimer {

  private final JobQueue queue;
  private final Clock clock;
  private final ZoneId zone;

  NightlyReviewTimer(
      JobQueue queue, Clock clock, @Value("${iokms.review.zone:Africa/Kigali}") ZoneId zone) {
    this.queue = queue;
    this.clock = clock;
    this.zone = zone;
  }

  /** Every night; the job's subject is the day it is for, so the logs show which night ran. */
  @Scheduled(
      cron = "${iokms.review.nightly-cron:0 0 2 * * *}",
      zone = "${iokms.review.zone:Africa/Kigali}")
  public Job queueNightlyCheck() {
    String day = LocalDate.now(clock.withZone(zone)).toString();
    Job job =
        Job.of(
            JobType.NIGHTLY_REVIEW,
            UUID.nameUUIDFromBytes(("nightly-review:" + day).getBytes(StandardCharsets.UTF_8)),
            Map.of("day", day));
    queue.push(job);
    return job;
  }
}
