package rw.ulk.iokms.ingestion.application;

import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

/**
 * Writes what an upload leaves in the database, all in the caller's transaction (spec D5 §2): the
 * file's record, its job status and the job itself in the outbox. Either all three are there or
 * none is, so no file waits for a job that never comes.
 */
@Component
public class UploadRecords {

  private final ItemFiles files;
  private final IngestionJobs jobs;
  private final Outbox outbox;

  public UploadRecords(ItemFiles files, IngestionJobs jobs, Outbox outbox) {
    this.files = files;
    this.jobs = jobs;
    this.outbox = outbox;
  }

  /**
   * @return the job's id, which is also the id of its status
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public UUID record(StoredFile file) {
    files.save(file);
    Job job =
        Job.of(
            JobType.FILE_UPLOADED,
            file.id(),
            Map.of(FileUploadedHandler.ITEM, file.item().value().toString()));
    jobs.create(job.id(), file.item(), file.id());
    outbox.add(job);
    return job.id();
  }
}
