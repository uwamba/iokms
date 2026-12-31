package rw.ulk.iokms.knowledge.application;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobHandler;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The nightly review check (spec D4 §4): flags every item whose review date has passed, then
 * re-scores the items that were already due. If some items could not be flagged the job fails, so
 * the worker retries it; the retry only finds the items still left.
 */
@Component
public class NightlyReviewHandler implements JobHandler {

  private static final Logger LOG = LoggerFactory.getLogger(NightlyReviewHandler.class);

  private final DueItems due;
  private final ReviewDueCheck check;
  private final Clock clock;

  public NightlyReviewHandler(DueItems due, ReviewDueCheck check, Clock clock) {
    this.due = due;
    this.check = check;
    this.clock = clock;
  }

  @Override
  public JobType type() {
    return JobType.NIGHTLY_REVIEW;
  }

  @Override
  public void handle(Job job) {
    List<ItemId> fallen = due.fallenDue(clock.instant());
    Set<ItemId> flagged = new HashSet<>();
    int failed = flagEach(fallen, flagged);
    check.rescore(due.stillDue().stream().filter(id -> !flagged.contains(id)).toList());
    if (LOG.isInfoEnabled()) {
      LOG.info("Nightly review check: {} items flagged, {} failed", flagged.size(), failed);
    }
    if (failed > 0) {
      throw new IllegalStateException(
          failed + " of " + fallen.size() + " due items could not be flagged");
    }
  }

  // One item that fails (for example edited at that moment) must not stop the others
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private int flagEach(List<ItemId> fallen, Set<ItemId> flagged) {
    int failed = 0;
    for (ItemId id : fallen) {
      try {
        if (check.flag(id)) {
          flagged.add(id);
        }
      } catch (RuntimeException e) {
        failed++;
        if (LOG.isWarnEnabled()) {
          LOG.warn("Could not flag item {} as due for review", id.value(), e);
        }
      }
    }
    return failed;
  }
}
