package rw.ulk.iokms.knowledge.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.application.JobQueue;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

class NightlyReviewTimerTest {

  /** 30 Dec 2026, 23:00 UTC, which is already 31 Dec at 01:00 in Kigali. */
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-30T23:00:00Z"), ZoneOffset.UTC);

  private final JobQueue queue = mock(JobQueue.class);

  @Test
  void eachNightOneJobForThatDayIsQueued() {
    NightlyReviewTimer timer = new NightlyReviewTimer(queue, CLOCK, ZoneId.of("Africa/Kigali"));

    Job job = timer.queueNightlyCheck();

    verify(queue).push(job);
    assertThat(job.type()).isEqualTo(JobType.NIGHTLY_REVIEW);
    assertThat(job.payload()).isEqualTo(Map.of("day", "2026-12-31"));
    assertThat(job.subjectId())
        .isEqualTo(
            UUID.nameUUIDFromBytes("nightly-review:2026-12-31".getBytes(StandardCharsets.UTF_8)));
    assertThat(job.attempt()).isEqualTo(Job.FIRST_ATTEMPT);
  }

  @Test
  void theDayFollowsTheConfiguredZone() {
    NightlyReviewTimer timer = new NightlyReviewTimer(queue, CLOCK, ZoneOffset.UTC);

    assertThat(timer.queueNightlyCheck().payload()).isEqualTo(Map.of("day", "2026-12-30"));
  }
}
