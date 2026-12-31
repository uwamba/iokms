package rw.ulk.iokms.ingestion.application;

import java.util.OptionalInt;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobHandler;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Indexes a newly published version: runs the whole pipeline for the job's item. */
@Component
public class PublishedItemHandler implements JobHandler {

  static final String VERSION = "version";

  private final IngestionPipeline pipeline;

  public PublishedItemHandler(@Qualifier(IngestionPipelines.TEXT) IngestionPipeline pipeline) {
    this.pipeline = pipeline;
  }

  @Override
  public JobType type() {
    return JobType.ITEM_PUBLISHED;
  }

  @Override
  public void handle(Job job) {
    String version = job.payload().get(VERSION);
    OptionalInt expected =
        version == null ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(version));
    pipeline.run(new IngestionContext(new ItemId(job.subjectId()), expected));
  }
}
