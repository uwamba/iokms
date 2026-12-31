package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.ingestion.domain.AllowedFiles;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.application.DraftFiles;
import rw.ulk.iokms.knowledge.application.DraftVersion;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.Conflict;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;

class FileUploadsTest {

  private static final SignedInUser ALICE =
      new SignedInUser(new UserId("kc-alice"), "alice", "Alice", Set.of("author"), Set.of());

  private final IngestionWorld world = new IngestionWorld();
  private final List<Job> outbox = new ArrayList<>();
  private final DraftFiles drafts = mock(DraftFiles.class);
  private final FileUploads uploads =
      new FileUploads(
          drafts,
          world.parser,
          world.store,
          new UploadRecords(world.files, world.jobs, outbox::add));
  private final ItemId item = new ItemId(UUID.randomUUID());
  private final DraftVersion draft = new DraftVersion(item, UUID.randomUUID(), 3);

  /** An upload whose first line is the type the fake parser "detects". */
  private static UploadedFile file(String name, String content, long size) {
    byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
    return new UploadedFile() {
      @Override
      public String name() {
        return name;
      }

      @Override
      public long size() {
        return size;
      }

      @Override
      public InputStream open() {
        return new ByteArrayInputStream(bytes);
      }
    };
  }

  private static UploadedFile file(String name, String content) {
    return file(name, content, content.getBytes(StandardCharsets.UTF_8).length);
  }

  private void refusedWith(UploadedFile file, String reason) {
    assertThatThrownBy(() -> uploads.upload(ALICE, item, file))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            refused ->
                assertThat(refused.errors()).containsExactly(new FieldError("file", reason)));
    assertThat(world.store.contents).isEmpty();
    assertThat(world.files.files).isEmpty();
    assertThat(outbox).isEmpty();
  }

  @Test
  void aFileIsStoredRecordedAndQueuedForTheDraftVersion() {
    when(drafts.draftFor(ALICE, item)).thenReturn(draft);

    UploadReceipt receipt =
        uploads.upload(ALICE, item, file("C:\\docs\\Run book.pdf", "application/pdf\nx"));

    StoredFile stored = world.files.files.get(receipt.fileId());
    assertThat(stored.key())
        .isEqualTo("items/" + item.value() + "/" + receipt.fileId() + "/Run book.pdf");
    assertThat(stored.fileName()).isEqualTo("Run book.pdf").isEqualTo(receipt.fileName());
    assertThat(stored.versionId()).isEqualTo(draft.versionId());
    assertThat(stored.versionNumber()).isEqualTo(3);
    assertThat(stored.mediaType()).isEqualTo("application/pdf");
    assertThat(stored.sizeBytes()).isEqualTo(17);
    // sha256sum of "application/pdf\nx"
    assertThat(stored.sha256())
        .isEqualTo("618b1859d829338c4217bdcdc363590b0b2c7781f475e9995b0f118c484619c6");
    assertThat(stored.uploadedBy()).isEqualTo(ALICE.id());
    assertThat(world.store.contents.get(stored.key())).hasSize(17);
    assertThat(outbox)
        .singleElement()
        .satisfies(job -> {
          assertThat(job.id()).isEqualTo(receipt.jobId());
          assertThat(job.type()).isEqualTo(JobType.FILE_UPLOADED);
          assertThat(job.subjectId()).isEqualTo(receipt.fileId());
          assertThat(job.payload()).isEqualTo(Map.of("item", item.value().toString()));
        });
    assertThat(world.jobs.find(receipt.jobId()).orElseThrow().status())
        .isEqualTo(IngestionStatus.QUEUED);
  }

  @Test
  void anEmptyFileIsRefused() {
    when(drafts.draftFor(ALICE, item)).thenReturn(draft);

    refusedWith(file("empty.txt", "", 0), "is empty");
  }

  @Test
  void aFileOver50MegabytesIsRefusedBeforeItIsRead() {
    when(drafts.draftFor(ALICE, item)).thenReturn(draft);

    refusedWith(
        file("big.pdf", "application/pdf\nx", AllowedFiles.MAX_BYTES + 1), "is larger than 50 MB");
  }

  @Test
  void exactly50MegabytesIsAllowed() {
    when(drafts.draftFor(ALICE, item)).thenReturn(draft);

    UploadReceipt receipt =
        uploads.upload(ALICE, item, file("big.pdf", "application/pdf\nx", AllowedFiles.MAX_BYTES));

    assertThat(world.files.files).containsKey(receipt.fileId());
  }

  @Test
  void aFileWhoseContentIsNotAnAcceptedTypeIsRefused() {
    when(drafts.draftFor(ALICE, item)).thenReturn(draft);

    refusedWith(
        file("tool.pdf", "application/x-msdownload\nMZ"),
        "must be a PDF, DOCX, ODT, TXT, MD, HTML or CSV file");
  }

  @Test
  void anItemThatIsNotADraftTakesNoFiles() {
    when(drafts.draftFor(ALICE, item))
        .thenThrow(
            new Conflict("NOT_A_DRAFT", "Files can only be added while the item is a draft"));

    assertThatThrownBy(() -> uploads.upload(ALICE, item, file("a.pdf", "application/pdf\nx")))
        .isInstanceOf(Conflict.class);
    assertThat(world.store.contents).isEmpty();
    assertThat(outbox).isEmpty();
  }
}
