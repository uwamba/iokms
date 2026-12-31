package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static rw.ulk.iokms.ingestion.application.IngestionWorld.IT_ONLY;
import static rw.ulk.iokms.ingestion.application.IngestionWorld.ORGANIZATION;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The ingestion module's job handlers and the backfill. */
class HandlersTest {

  private final IngestionWorld world = new IngestionWorld();
  private final PublishedItemHandler published = new PublishedItemHandler(world.pipeline);
  private final AccessChangedHandler accessChanged =
      new AccessChangedHandler(world.source, world.index);
  private final IndexBackfill backfill =
      new IndexBackfill(world.source, world.index, world.outbox::add);
  private final ItemId item = new ItemId(UUID.randomUUID());

  private static Job job(JobType type, ItemId item, Map<String, String> payload) {
    return Job.of(type, item.value(), payload);
  }

  @Test
  void eachHandlerHandlesItsOwnJobType() {
    assertThat(published.type()).isEqualTo(JobType.ITEM_PUBLISHED);
    assertThat(accessChanged.type()).isEqualTo(JobType.ITEM_ACCESS_CHANGED);
  }

  @Test
  void aPublishedJobIndexesTheVersionItNames() {
    world.publish(item, 2, "Text.", ORGANIZATION);

    published.handle(job(JobType.ITEM_PUBLISHED, item, Map.of("version", "1")));
    assertThat(world.index.versions).doesNotContainKey(item);

    published.handle(job(JobType.ITEM_PUBLISHED, item, Map.of("version", "2")));
    assertThat(world.index.versions).containsKey(item);
  }

  @Test
  void aPublishedJobWithoutAVersionIndexesTheLiveOne() {
    world.publish(item, 4, "Text.", ORGANIZATION);

    published.handle(job(JobType.ITEM_PUBLISHED, item, Map.of()));

    assertThat(world.index.versions).containsKey(item);
  }

  @Test
  void anAccessChangeCopiesTheCurrentRulesOntoTheChunks() {
    world.publish(item, 1, "Text.", ORGANIZATION);
    published.handle(job(JobType.ITEM_PUBLISHED, item, Map.of()));
    world.publish(item, 1, "Text.", IT_ONLY);

    accessChanged.handle(job(JobType.ITEM_ACCESS_CHANGED, item, Map.of()));

    assertThat(world.index.versions.get(item).policy()).isEqualTo(IT_ONLY);
  }

  @Test
  void anAccessChangeOfAnItemThatIsGoneRemovesItsChunks() {
    world.publish(item, 1, "Text.", ORGANIZATION);
    published.handle(job(JobType.ITEM_PUBLISHED, item, Map.of()));
    world.source.published.remove(item);
    world.source.facts.remove(item);

    accessChanged.handle(job(JobType.ITEM_ACCESS_CHANGED, item, Map.of()));

    assertThat(world.index.versions).doesNotContainKey(item);
  }

  @Test
  void theBackfillQueuesOnlyPublishedItemsWithoutChunks() {
    ItemId indexed = new ItemId(UUID.randomUUID());
    world.publish(indexed, 1, "Text.", ORGANIZATION);
    published.handle(job(JobType.ITEM_PUBLISHED, indexed, Map.of()));
    world.publish(item, 1, "Text.", ORGANIZATION);

    assertThat(backfill.queueMissing()).isOne();

    assertThat(world.outbox)
        .singleElement()
        .satisfies(queued -> {
          assertThat(queued.type()).isEqualTo(JobType.ITEM_PUBLISHED);
          assertThat(queued.subjectId()).isEqualTo(item.value());
          assertThat(queued.payload()).isEmpty();
        });
  }
}
