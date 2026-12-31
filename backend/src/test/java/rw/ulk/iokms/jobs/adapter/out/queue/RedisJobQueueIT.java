package rw.ulk.iokms.jobs.adapter.out.queue;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.RedisAvailable;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

@IntegrationTest
@ExtendWith(RedisAvailable.class)
class RedisJobQueueIT {

  private static final Duration WAIT = Duration.ofMillis(200);

  @Autowired private RedisJobQueue queue;
  @Autowired private StringRedisTemplate redis;
  @Autowired private ObjectMapper json;

  @BeforeEach
  void emptyQueue() {
    redis.delete(
        java.util.List.of(
            RedisJobQueue.QUEUE, RedisJobQueue.RUNNING, RedisJobQueue.DEAD, RedisJobQueue.DELAYED));
  }

  private static Job job(String version) {
    return Job.of(
        JobType.ITEM_PUBLISHED, UUID.randomUUID(), Map.of("version", version, "by", "bob"));
  }

  private long size(String list) {
    return redis.opsForList().size(list);
  }

  @Test
  void jobsComeOutWholeAndInTheOrderTheyWentIn() {
    Job first = job("1");
    Job second = job("2").nextAttempt();
    queue.push(first);
    queue.push(second);

    assertThat(queue.take(WAIT)).contains(first);
    assertThat(queue.take(WAIT)).contains(second);
    assertThat(queue.take(WAIT)).isEmpty();
  }

  @Test
  void aTakenJobIsRecordedAsRunningUntilItIsDone() {
    Job job = job("1");
    queue.push(job);

    Job taken = queue.take(WAIT).orElseThrow();
    assertThat(size(RedisJobQueue.QUEUE)).isZero();
    assertThat(size(RedisJobQueue.RUNNING)).isOne();

    queue.done(taken);
    assertThat(size(RedisJobQueue.RUNNING)).isZero();
  }

  @Test
  void jobsLeftRunningByACrashedWorkerArePutBackFirst() {
    Job interrupted = job("1");
    Job waiting = job("2");
    queue.push(interrupted);
    queue.take(WAIT);
    queue.push(waiting);

    assertThat(queue.recoverUnfinished()).isOne();
    assertThat(queue.recoverUnfinished()).isZero();

    assertThat(queue.take(WAIT)).contains(interrupted);
    assertThat(queue.take(WAIT)).contains(waiting);
  }

  @Test
  void aDeadLetterKeepsTheJobAndTheReason() {
    Job job = job("1");
    queue.push(job);
    queue.take(WAIT);

    queue.deadLetter(job, "index down");

    assertThat(size(RedisJobQueue.RUNNING)).isZero();
    assertThat(redis.opsForList().range(RedisJobQueue.DEAD, 0, -1))
        .singleElement()
        .satisfies(
            entry -> assertThat(entry).contains("\"reason\":\"index down\"", job.id().toString()));
  }

  @Test
  void aRetryWaitsUntilItsDelayHasPassed() {
    Instant now = Instant.parse("2026-12-30T08:00:00Z");
    RedisJobQueue before = new RedisJobQueue(redis, json, Clock.fixed(now, ZoneOffset.UTC));
    RedisJobQueue after =
        new RedisJobQueue(redis, json, Clock.fixed(now.plusSeconds(11), ZoneOffset.UTC));
    Job job = job("1");
    before.push(job);
    Job taken = before.take(WAIT).orElseThrow();

    before.retryLater(taken, taken.nextAttempt(), Duration.ofSeconds(10));

    assertThat(size(RedisJobQueue.RUNNING)).isZero();
    assertThat(before.take(WAIT)).isEmpty();
    assertThat(after.take(WAIT)).contains(job.nextAttempt());
    assertThat(redis.opsForZSet().size(RedisJobQueue.DELAYED)).isZero();
    assertThat(after.take(WAIT)).isEmpty();
  }
}
