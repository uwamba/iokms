package rw.ulk.iokms.jobs.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.RedisAvailable;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The plan's "done when" for Step 10: from an approval to a finished job, on the real database and
 * Redis, through a queue outage and a worker crash, no job is lost and a repeat does no harm. The
 * job is run by the real indexing pipeline, with a fake model.
 */
@IntegrationTest
@ExtendWith(RedisAvailable.class)
@Import({PublishedItems.class, FakeEmbedding.class})
class NoJobIsLostIT {

  private static final Duration WAIT = Duration.ofMillis(200);

  @Autowired private PublishedItems items;
  @Autowired private OutboxRelay relay;
  @Autowired private UnsentJobs unsent;
  @Autowired private JobQueue queue;
  @Autowired private JobWorker worker;
  @Autowired private TransactionTemplate tx;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private StringRedisTemplate redis;

  @BeforeEach
  void world() {
    jdbc.update("UPDATE outbox_event SET sent_at = now() WHERE sent_at IS NULL");
    redis.delete(redis.keys("iokms:jobs*"));
    items.freshDepartment();
  }

  private boolean sent(ItemId id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT bool_and(sent_at IS NOT NULL) FROM outbox_event WHERE aggregate_id = ?",
            Boolean.class,
            id.value()));
  }

  /** Runs jobs until the queue is empty; returns how many ran. */
  private int runAll() {
    int ran = 0;
    while (worker.runOnce(WAIT)) {
      ran++;
    }
    return ran;
  }

  private List<String> chunkIds(ItemId id) {
    return jdbc.queryForList(
        "SELECT id::text FROM chunk WHERE item_id = ? ORDER BY position", String.class, id.value());
  }

  @Test
  void anApprovedItemsJobSurvivesAQueueOutageAndAWorkerCrash() {
    ItemId id = items.published("Restore from backup");
    assertThat(sent(id)).isFalse();

    // 1. Redis is down: the relay fails and the job stays in the outbox
    JobQueue down = mock(JobQueue.class);
    doThrow(new IllegalStateException("redis down")).when(down).push(any());
    OutboxRelay failing = new OutboxRelay(unsent, down);
    assertThatThrownBy(() -> tx.executeWithoutResult(status -> failing.relayBatch()))
        .hasMessage("redis down");
    assertThat(sent(id)).isFalse();

    // 2. Redis is back: the relay sends it, with the trust job the approval also queued
    assertThat(relay.relayBatch()).isEqualTo(2);
    assertThat(sent(id)).isTrue();

    // 3. A worker takes it and crashes before finishing: nothing is left to take, nothing indexed
    Job taken = queue.take(WAIT).orElseThrow();
    assertThat(taken.subjectId()).isEqualTo(id.value());
    assertThat(taken.payload()).containsEntry("version", "1");
    assertThat(runAll()).isOne();
    assertThat(chunkIds(id)).isEmpty();

    // 4. The next worker puts it back on start and runs it
    assertThat(queue.recoverUnfinished()).isOne();
    assertThat(worker.runOnce(WAIT)).isTrue();
    assertThat(chunkIds(id)).isNotEmpty();
    assertThat(redis.opsForList().size("iokms:jobs:running")).isZero();
  }

  @Test
  void aJobThatRunsTwiceLeavesTheSameChunks() {
    ItemId id = items.published("## One\nFirst part.\n\n## Two\nSecond part.");
    relay.relayBatch();
    Job job = queue.take(WAIT).orElseThrow();
    queue.push(job);
    queue.done(job);
    runAll();
    int first = chunkIds(id).size();

    queue.push(job);
    runAll();

    assertThat(chunkIds(id)).hasSize(first);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT position) FROM chunk WHERE item_id = ?",
                Integer.class,
                id.value()))
        .isEqualTo(first);
  }

  @Test
  void aSecondRelayRoundSendsNothingAgain() {
    items.published("Text");

    assertThat(relay.relayBatch()).isEqualTo(2);
    assertThat(relay.relayBatch()).isZero();
  }
}
