package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.ingestion.application.IngestionWorld.IT_ONLY;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.jobs.application.JobRefused;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

class FileUploadedHandlerTest {

  private final IngestionWorld world = new IngestionWorld();
  private final ItemId item = new ItemId(UUID.randomUUID());

  /** The job an upload queues, with its status recorded as queued. */
  private Job queued(StoredFile file) {
    Job job =
        Job.of(
            JobType.FILE_UPLOADED,
            file.id(),
            Map.of(FileUploadedHandler.ITEM, item.value().toString()));
    world.jobs.create(job.id(), item, file.id());
    return job;
  }

  private IngestionJobView status(Job job) {
    return world.jobs.find(job.id()).orElseThrow();
  }

  @Test
  void aFileIsIndexedUnderTheItemAndTheFileNameWithItsVersionAndRules() throws IOException {
    StoredFile file = world.storeFile(item, 2, "application/pdf\n# Restore\nCopy the backup.");
    Job job = queued(file);

    world.fileHandler.handle(job);

    IndexedFile indexed = world.index.files.get(file.id());
    assertThat(indexed)
        .isEqualTo(new IndexedFile(item, file.versionId(), file.id(), 2, IT_ONLY, "fake-embed"));
    assertThat(world.index.fileEntries.get(file.id()))
        .singleElement()
        .satisfies(entry ->
            // the world's small chunk settings cut headings to 30 characters
            assertThat(entry.chunk().text())
                .isEqualTo("Core database recovery › runbo\n\nCopy the backup."));
    assertThat(world.index.versions).doesNotContainKey(item);
  }

  @Test
  void theStatusFollowsEveryStepAndEndsWithTheChunkCount() throws IOException {
    Job job = queued(world.storeFile(item, 1, "application/pdf\nOne.\nTwo."));

    world.fileHandler.handle(job);

    assertThat(world.jobs.steps).containsExactly(StepName.values());
    assertThat(status(job).status()).isEqualTo(IngestionStatus.SUCCEEDED);
    assertThat(status(job).attempts()).isEqualTo(1);
    assertThat(status(job).chunkCount()).isEqualTo(2);
  }

  @Test
  void aFileWhoseContentIsNotAnAcceptedTypeIsRefused() throws IOException {
    Job job = queued(world.storeFile(item, 1, "application/x-msdownload\nMZ"));

    assertThatThrownBy(() -> world.fileHandler.handle(job))
        .isInstanceOf(JobRefused.class)
        .hasMessage("The file must be a PDF, DOCX, ODT, TXT, MD, HTML or CSV file");
    assertThat(world.index.files).isEmpty();
  }

  @Test
  void aFileWithoutTextIsRefusedInPlainWords() throws IOException {
    Job job = queued(world.storeFile(item, 1, "application/pdf\n# Scan\n "));

    assertThatThrownBy(() -> world.fileHandler.handle(job))
        .isInstanceOf(JobRefused.class)
        .hasMessageStartingWith("No text was found in the file.");
  }

  @Test
  void aFileServerThatCannotBeReachedIsAFailureToRetry() throws IOException {
    Job job = queued(world.storeFile(item, 1, "application/pdf\nText."));
    world.store.down = true;

    assertThatThrownBy(() -> world.fileHandler.handle(job))
        .isInstanceOf(UncheckedIOException.class);
    assertThat(status(job).status()).isEqualTo(IngestionStatus.RUNNING);
  }

  @Test
  void aFailureIsShownInPlainWordsAsFailedOrDeadLetter() throws IOException {
    Job job = queued(world.storeFile(item, 1, "application/pdf\nText."));
    RuntimeException bug = new IllegalStateException("NullPointer at line 42");

    world.fileHandler.failed(job, bug, true);
    assertThat(status(job).status()).isEqualTo(IngestionStatus.FAILED);
    assertThat(status(job).error()).isEqualTo("Indexing failed and will be tried again.");

    world.fileHandler.failed(job, bug, false);
    assertThat(status(job).status()).isEqualTo(IngestionStatus.DEAD_LETTER);
    assertThat(status(job).error())
        .isEqualTo("Indexing failed after 3 attempts. An administrator must look at it.");

    world.fileHandler.failed(job, new JobRefused("The file is damaged"), false);
    assertThat(status(job).error()).isEqualTo("The file is damaged");
  }

  @Test
  void aFileThatIsGoneHasNothingToIndex() throws IOException {
    StoredFile file = world.storeFile(item, 1, "application/pdf\nText.");
    Job job = queued(file);
    world.files.files.remove(file.id());

    world.fileHandler.handle(job);

    assertThat(world.index.files).isEmpty();
    assertThat(status(job).status()).isEqualTo(IngestionStatus.SUCCEEDED);
    assertThat(status(job).chunkCount()).isZero();
  }

  @Test
  void aJobThatDoesNotNameItsItemIsRefused() {
    Job job = Job.of(JobType.FILE_UPLOADED, UUID.randomUUID(), Map.of());

    assertThatThrownBy(() -> world.fileHandler.handle(job))
        .isInstanceOf(JobRefused.class)
        .hasMessage("The job does not name its item");
    assertThat(world.fileHandler.type()).isEqualTo(JobType.FILE_UPLOADED);
  }

  @Test
  void aTextRunHasNoFileToFetch() {
    IngestionContext context = new IngestionContext(item, java.util.OptionalInt.empty());

    assertThatThrownBy(() -> new FileFetchStep(world.files, world.source).execute(context))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(context::requireFile).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(context::requireFacts).isInstanceOf(IllegalStateException.class);
  }
}
