package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.RedisAvailable;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.jobs.application.JobWorker;
import rw.ulk.iokms.jobs.application.OutboxRelay;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The whole way from an approval to searchable chunks, on the real database and Redis, with a fake
 * model: outbox, relay, queue, worker, the six steps, and the chunk table.
 */
@IntegrationTest
@ExtendWith(RedisAvailable.class)
@Import({PublishedItems.class, FakeEmbedding.class})
class PublishToIndexIT {

  private static final Duration WAIT = Duration.ofMillis(200);

  @Autowired private PublishedItems items;
  @Autowired private OutboxRelay relay;
  @Autowired private JobWorker worker;
  @Autowired private IndexBackfill backfill;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private StringRedisTemplate redis;

  @BeforeEach
  void world() {
    jdbc.update("UPDATE outbox_event SET sent_at = now() WHERE sent_at IS NULL");
    redis.delete(redis.keys("iokms:jobs*"));
    items.freshDepartment();
  }

  /** Relays the outbox, then runs jobs until the queue is empty; returns how many ran. */
  private int runJobs() {
    relay.relayBatch();
    int ran = 0;
    while (worker.runOnce(WAIT)) {
      ran++;
    }
    return ran;
  }

  private List<Map<String, Object>> chunks(ItemId id) {
    return jdbc.queryForList(
        "SELECT text, model, visibility, classification, vector_dims(embedding) AS dims FROM chunk"
            + " WHERE item_id = ? ORDER BY position",
        id.value());
  }

  @Test
  void anApprovedItemBecomesSearchableChunks() {
    ItemId id = items.published("## Steps\nStop the app.\n\n## Checks\nPing it.");

    runJobs();

    assertThat(chunks(id))
        .extracting(row -> row.get("text"))
        .containsExactly(
            "Core database recovery › Steps\n\nStop the app.",
            "Core database recovery › Checks\n\nPing it.");
    assertThat(chunks(id))
        .allSatisfy(row ->
            assertThat(row)
                .containsEntry("model", FakeEmbedding.MODEL)
                .containsEntry("dims", FakeEmbedding.DIMENSIONS)
                .containsEntry("visibility", "DEPARTMENT"));
  }

  @Test
  void aNewVersionReplacesTheChunksOfTheOldOne() {
    ItemId id = items.published("Old text.");
    runJobs();

    items.republish(id, "New text.");
    runJobs();

    assertThat(chunks(id))
        .extracting(row -> row.get("text"))
        .noneMatch(t -> t.toString().contains("Old"));
    assertThat(chunks(id))
        .extracting(row -> row.get("text"))
        .anyMatch(t -> t.toString().contains("New text."));
  }

  @Test
  void narrowingThePolicyNarrowsTheChunks() {
    ItemId id = items.published("Text.");
    runJobs();

    items.changeClassification(id, Classification.CONFIDENTIAL);
    runJobs();

    assertThat(chunks(id))
        .isNotEmpty()
        .allSatisfy(row -> assertThat(row).containsEntry("classification", "CONFIDENTIAL"));
  }

  @Test
  void theBackfillIndexesAPublishedItemThatHasNoChunks() {
    ItemId id = items.published("Published before the worker ran.");
    jdbc.update("UPDATE outbox_event SET sent_at = now() WHERE sent_at IS NULL");

    assertThat(backfill.queueMissing()).isPositive();
    runJobs();

    assertThat(chunks(id)).isNotEmpty();
    assertThat(backfill.queueMissing()).isZero();
  }
}
