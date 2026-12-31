package rw.ulk.iokms.trust.adapter.in.scheduling;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.trust.application.TrustBackfill;

/** In the worker role, queues a trust score for published items that have none yet. */
@Component
@ConditionalOnProperty(name = "iokms.worker.enabled", havingValue = "true")
public class TrustBackfillOnStart {

  private static final Logger LOG = LoggerFactory.getLogger(TrustBackfillOnStart.class);

  private final TrustBackfill backfill;

  TrustBackfillOnStart(TrustBackfill backfill) {
    this.backfill = backfill;
  }

  @EventListener(ApplicationReadyEvent.class)
  public int queueMissing() {
    int queued = backfill.queueMissing();
    if (LOG.isInfoEnabled()) {
      LOG.info("Queued trust scores for {} published items without one", queued);
    }
    return queued;
  }
}
