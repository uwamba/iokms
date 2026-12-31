package rw.ulk.iokms.jobs.adapter.out.queue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.redis.connection.RedisListCommands.Direction;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobQueue;
import rw.ulk.iokms.jobs.domain.Job;

/**
 * The job queue as three Redis lists and one sorted set (spec D1 §2).
 *
 * <p>Jobs enter {@link #QUEUE} on the left and leave on the right. Taking a job moves it atomically
 * into {@link #RUNNING} (BLMOVE), where it stays until it is done, so a crash cannot lose it. A job
 * is written as JSON with sorted keys, so the same job always gives the same text, which is how
 * {@link #done} finds it again. A retry waits in the sorted set {@link #DELAYED}, scored by the
 * time it is due, until a later {@link #take} moves it into the queue.
 */
@Component
public class RedisJobQueue implements JobQueue {

  static final String QUEUE = "iokms:jobs";
  static final String RUNNING = "iokms:jobs:running";
  static final String DEAD = "iokms:jobs:dead";
  static final String DELAYED = "iokms:jobs:delayed";

  private final StringRedisTemplate redis;
  private final ObjectMapper json;
  private final Clock clock;

  RedisJobQueue(StringRedisTemplate redis, ObjectMapper json, Clock clock) {
    this.redis = redis;
    this.json = json.copy().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
    this.clock = clock;
  }

  @Override
  public void push(Job job) {
    lists().leftPush(QUEUE, write(job));
  }

  @Override
  public Optional<Job> take(Duration wait) {
    releaseDueRetries();
    String taken = lists().move(QUEUE, Direction.RIGHT, RUNNING, Direction.LEFT, wait);
    return Optional.ofNullable(taken).map(this::read);
  }

  @Override
  public void done(Job job) {
    lists().remove(RUNNING, 1, write(job));
  }

  @Override
  public void retryLater(Job taken, Job next, Duration delay) {
    long due = clock.instant().plus(delay).toEpochMilli();
    redis.opsForZSet().add(DELAYED, write(next), due);
    done(taken);
  }

  @Override
  public void deadLetter(Job job, String reason) {
    lists().leftPush(DEAD, write(Map.of("job", job, "reason", reason)));
    done(job);
  }

  @Override
  public int recoverUnfinished() {
    int recovered = 0;
    while (lists().move(RUNNING, Direction.RIGHT, QUEUE, Direction.RIGHT) != null) {
      recovered++;
    }
    return recovered;
  }

  /**
   * Moves the retries whose delay has passed into the queue. Only the worker whose ZREM removed a
   * retry pushes it, so two workers never queue the same retry twice.
   */
  private void releaseDueRetries() {
    Set<String> due = redis.opsForZSet().rangeByScore(DELAYED, 0, clock.millis());
    if (due == null) {
      return;
    }
    for (String retry : due) {
      Long removed = redis.opsForZSet().remove(DELAYED, retry);
      if (removed != null && removed == 1) {
        lists().leftPush(QUEUE, retry);
      }
    }
  }

  private ListOperations<String, String> lists() {
    return redis.opsForList();
  }

  private String write(Object value) {
    try {
      return json.writeValueAsString(value);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("cannot write a job", e);
    }
  }

  private Job read(String text) {
    try {
      return json.readValue(text, Job.class);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("cannot read a job", e);
    }
  }
}
