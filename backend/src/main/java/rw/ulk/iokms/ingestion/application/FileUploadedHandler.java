package rw.ulk.iokms.ingestion.application;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.jobs.application.JobHandler;
import rw.ulk.iokms.jobs.application.JobRefused;
import rw.ulk.iokms.jobs.application.JobWorker;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * Indexes an uploaded file and keeps its job status up to date for the user: running with the step
 * reached, then succeeded with the number of chunks, or failed in plain words.
 */
@Component
public class FileUploadedHandler implements JobHandler {

  static final String ITEM = "item";
  static final String WILL_RETRY = "Indexing failed and will be tried again.";
  static final String GAVE_UP =
      "Indexing failed after "
          + JobWorker.MAX_ATTEMPTS
          + " attempts. An administrator must look at it.";

  private final IngestionPipeline pipeline;
  private final IngestionJobs jobs;

  public FileUploadedHandler(
      @Qualifier(IngestionPipelines.FILE) IngestionPipeline pipeline, IngestionJobs jobs) {
    this.pipeline = pipeline;
    this.jobs = jobs;
  }

  @Override
  public JobType type() {
    return JobType.FILE_UPLOADED;
  }

  @Override
  public void handle(Job job) {
    String item = job.payload().get(ITEM);
    if (item == null) {
      throw new JobRefused("The job does not name its item");
    }
    jobs.running(job.id(), job.attempt());
    IngestionContext context =
        IngestionContext.forFile(
            new ItemId(UUID.fromString(item)),
            job.subjectId(),
            (StepName step) -> jobs.reached(job.id(), step));
    pipeline.run(context);
    jobs.succeeded(job.id(), context.chunks().size());
  }

  @Override
  public void failed(Job job, RuntimeException failure, boolean willRetry) {
    jobs.failed(job.id(), message(failure, willRetry), willRetry);
  }

  /** Plain words for the user, never a stack trace (spec D6). */
  static String message(RuntimeException failure, boolean willRetry) {
    if (failure instanceof JobRefused refused) {
      return refused.getMessage();
    }
    return willRetry ? WILL_RETRY : GAVE_UP;
  }
}
