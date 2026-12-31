package rw.ulk.iokms.ingestion.application;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * Queues indexing for every published item that has no chunks, such as items published before the
 * worker existed. Running it again queues only what is still missing.
 */
@Service
public class IndexBackfill {

  private final PublishedSource source;
  private final ChunkIndex index;
  private final Outbox outbox;

  public IndexBackfill(PublishedSource source, ChunkIndex index, Outbox outbox) {
    this.source = source;
    this.index = index;
    this.outbox = outbox;
  }

  /** Returns how many items were queued. */
  @Transactional
  public int queueMissing() {
    Set<ItemId> indexed = index.indexedItems();
    List<ItemId> missing =
        source.publishedItems().stream().filter(item -> !indexed.contains(item)).toList();
    missing.forEach(item -> outbox.add(Job.of(JobType.ITEM_PUBLISHED, item.value(), Map.of())));
    return missing.size();
  }
}
