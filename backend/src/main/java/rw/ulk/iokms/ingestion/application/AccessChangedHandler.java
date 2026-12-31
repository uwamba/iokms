package rw.ulk.iokms.ingestion.application;

import java.util.Optional;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobHandler;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.application.ItemFacts;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * Copies an item's current access rules onto all its chunks, of text and files, so search never
 * uses old rules (spec D5 §1). It reads the rules when it runs, not from the job, so an old job
 * cannot undo a newer change.
 */
@Component
public class AccessChangedHandler implements JobHandler {

  private final PublishedSource source;
  private final ChunkIndex index;

  public AccessChangedHandler(PublishedSource source, ChunkIndex index) {
    this.source = source;
    this.index = index;
  }

  @Override
  public JobType type() {
    return JobType.ITEM_ACCESS_CHANGED;
  }

  @Override
  public void handle(Job job) {
    ItemId item = new ItemId(job.subjectId());
    Optional<ItemFacts> facts = source.facts(item);
    if (facts.isPresent()) {
      index.updateAccess(item, facts.get().policy());
    } else {
      index.remove(item);
    }
  }
}
