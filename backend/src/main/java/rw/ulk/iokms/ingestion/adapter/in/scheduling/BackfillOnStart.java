package rw.ulk.iokms.ingestion.adapter.in.scheduling;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.application.IndexBackfill;

/** In the worker role, queues indexing for published items that have no chunks yet. */
@Component
@ConditionalOnProperty(name = "iokms.worker.enabled", havingValue = "true")
public class BackfillOnStart {

  private static final Logger LOG = LoggerFactory.getLogger(BackfillOnStart.class);

  private final IndexBackfill backfill;

  BackfillOnStart(IndexBackfill backfill) {
    this.backfill = backfill;
  }

  @EventListener(ApplicationReadyEvent.class)
  public int queueMissing() {
    int queued = backfill.queueMissing();
    if (LOG.isInfoEnabled()) {
      LOG.info("Queued indexing for {} published items without chunks", queued);
    }
    return queued;
  }
}
