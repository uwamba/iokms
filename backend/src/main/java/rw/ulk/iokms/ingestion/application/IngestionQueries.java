package rw.ulk.iokms.ingestion.application;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.NotFound;

/**
 * The status of uploads. Anyone who may read the item may see its jobs; to anyone else a job does
 * not exist (spec D6: hidden items answer 404).
 */
@Service
@Transactional(readOnly = true)
public class IngestionQueries {

  private final IngestionJobs jobs;
  private final ItemReader reader;

  public IngestionQueries(IngestionJobs jobs, ItemReader reader) {
    this.jobs = jobs;
    this.reader = reader;
  }

  /**
   * @throws NotFound if there is no such job, or the user may not read its item
   */
  // The item's NotFound is replaced on purpose: a hidden item's job must look like no job at all
  @SuppressWarnings("PMD.PreserveStackTrace")
  public IngestionJobView job(SignedInUser user, UUID jobId) {
    NotFound missing = new NotFound("Ingestion job " + jobId);
    IngestionJobView job = jobs.find(jobId).orElseThrow(() -> missing);
    try {
      reader.get(user, new ItemId(job.itemId()));
    } catch (NotFound hidden) {
      throw missing;
    }
    return job;
  }

  /** The item's jobs, newest first. */
  public List<IngestionJobView> forItem(SignedInUser user, ItemId item) {
    reader.get(user, item);
    return jobs.forItem(item);
  }
}
