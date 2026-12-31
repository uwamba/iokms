package rw.ulk.iokms.ingestion.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The status of each upload's job, as users see it (spec D6 "Ingestion jobs"). */
public interface IngestionJobs {

  /** Records a new job as queued. */
  void create(UUID jobId, ItemId item, UUID fileId);

  Optional<IngestionJobView> find(UUID jobId);

  /** The item's jobs, newest first. */
  List<IngestionJobView> forItem(ItemId item);

  /** An attempt started: running, with no step reached yet and no error. */
  void running(UUID jobId, int attempt);

  void reached(UUID jobId, StepName step);

  void succeeded(UUID jobId, int chunkCount);

  /**
   * @param error plain words for the user
   * @param willRetry FAILED if another attempt is planned, otherwise DEAD_LETTER
   */
  void failed(UUID jobId, String error, boolean willRetry);
}
