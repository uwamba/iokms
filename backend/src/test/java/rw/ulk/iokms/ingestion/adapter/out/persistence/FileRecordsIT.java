package rw.ulk.iokms.ingestion.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.ingestion.application.IndexEntry;
import rw.ulk.iokms.ingestion.application.IndexedFile;
import rw.ulk.iokms.ingestion.application.IndexedVersion;
import rw.ulk.iokms.ingestion.application.IngestionJobView;
import rw.ulk.iokms.ingestion.application.StoredFile;
import rw.ulk.iokms.ingestion.domain.Chunk;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.knowledge.application.ItemFacts;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.application.VersionKeys;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Files, their job statuses and their chunks on the real database (migration V6). */
@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class FileRecordsIT {

  @Autowired private JdbcItemFiles files;
  @Autowired private JdbcIngestionJobs jobs;
  @Autowired private JdbcChunkIndex index;
  @Autowired private PublishedItems items;
  @Autowired private PublishedSource source;
  @Autowired private VersionKeys versions;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void department() {
    items.freshDepartment();
  }

  private StoredFile file(ItemId item, int versionNumber) {
    UUID id = UUID.randomUUID();
    StoredFile file =
        new StoredFile(
            id,
            item,
            versions.versionId(item, versionNumber),
            versionNumber,
            "items/" + item.value() + "/" + id + "/runbook.pdf",
            "runbook.pdf",
            "application/pdf",
            48_213,
            "a".repeat(64),
            items.author().id());
    files.save(file);
    return file;
  }

  private void indexFile(StoredFile file, String... texts) {
    AccessPolicy policy = source.facts(file.item()).map(ItemFacts::policy).orElseThrow();
    index.replaceFile(
        new IndexedFile(
            file.item(), file.versionId(), file.id(), file.versionNumber(), policy, "m1"),
        entries(texts));
  }

  private void indexText(ItemId item, String... texts) {
    PublishedContent content = source.published(item).orElseThrow();
    index.replace(
        new IndexedVersion(
            item, content.versionId(), content.versionNumber(), content.policy(), "m1"),
        entries(texts));
  }

  private static List<IndexEntry> entries(String... texts) {
    return IntStream.range(0, texts.length)
        .mapToObj(i -> new IndexEntry(new Chunk(i, texts[i]), FakeEmbedding.vector(texts[i])))
        .toList();
  }

  /** "text:published" for each chunk of the item, files last. */
  private List<String> chunks(ItemId item) {
    return jdbc.queryForList(
        "SELECT text || ':' || published FROM chunk WHERE item_id = ?"
            + " ORDER BY file_id NULLS FIRST, position",
        String.class,
        item.value());
  }

  @Test
  void aFileRecordReadsBackAsStored() {
    ItemId item = items.draft("Text.");
    StoredFile file = file(item, 1);

    assertThat(files.find(file.id())).contains(file);
    assertThat(files.find(UUID.randomUUID())).isEmpty();
  }

  @Test
  void aJobGoesFromQueuedThroughItsStepsToSucceeded() {
    ItemId item = items.draft("Text.");
    StoredFile file = file(item, 1);
    UUID jobId = UUID.randomUUID();

    jobs.create(jobId, item, file.id());
    IngestionJobView queued = jobs.find(jobId).orElseThrow();
    jobs.running(jobId, 1);
    jobs.reached(jobId, StepName.EMBED);
    IngestionJobView running = jobs.find(jobId).orElseThrow();
    jobs.succeeded(jobId, 7);
    IngestionJobView done = jobs.find(jobId).orElseThrow();

    assertThat(queued.status()).isEqualTo(IngestionStatus.QUEUED);
    assertThat(queued.step()).isNull();
    assertThat(queued.fileName()).isEqualTo("runbook.pdf");
    assertThat(queued.sizeBytes()).isEqualTo(48_213);
    assertThat(queued.maxAttempts()).isEqualTo(3);
    assertThat(running.status()).isEqualTo(IngestionStatus.RUNNING);
    assertThat(running.step()).isEqualTo(StepName.EMBED);
    assertThat(running.attempts()).isEqualTo(1);
    assertThat(done.status()).isEqualTo(IngestionStatus.SUCCEEDED);
    assertThat(done.chunkCount()).isEqualTo(7);
    assertThat(done.error()).isNull();
  }

  @Test
  void aFailureIsFailedWhileARetryIsPlannedThenDeadLetter() {
    ItemId item = items.draft("Text.");
    UUID jobId = UUID.randomUUID();
    jobs.create(jobId, item, file(item, 1).id());

    jobs.failed(jobId, "Indexing failed and will be tried again.", true);
    IngestionJobView failed = jobs.find(jobId).orElseThrow();
    jobs.running(jobId, 2);
    IngestionJobView retried = jobs.find(jobId).orElseThrow();
    jobs.failed(jobId, "Gave up.", false);

    assertThat(failed.status()).isEqualTo(IngestionStatus.FAILED);
    assertThat(failed.error()).isEqualTo("Indexing failed and will be tried again.");
    assertThat(retried.error()).isNull();
    assertThat(jobs.find(jobId).orElseThrow().status()).isEqualTo(IngestionStatus.DEAD_LETTER);
    assertThat(jobs.find(jobId).orElseThrow().error()).isEqualTo("Gave up.");
  }

  @Test
  void anItemsJobsAreListedNewestFirst() {
    ItemId item = items.draft("Text.");
    UUID older = UUID.randomUUID();
    UUID newer = UUID.randomUUID();
    jobs.create(older, item, file(item, 1).id());
    jdbc.update(
        "UPDATE ingestion_job SET created_at = now() - interval '1 hour' WHERE id = ?", older);
    jobs.create(newer, item, file(item, 1).id());

    assertThat(jobs.forItem(item)).extracting(IngestionJobView::id).containsExactly(newer, older);
    assertThat(jobs.forItem(items.draft("Other."))).isEmpty();
  }

  @Test
  void aDraftsFileChunksStayHiddenUntilItsVersionIsPublished() {
    ItemId item = items.draft("Text.");
    StoredFile file = file(item, 1);

    indexFile(file, "From the file.");
    assertThat(chunks(item)).containsExactly("From the file.:false");

    items.approve(item);
    indexText(item, "Text.");
    assertThat(chunks(item)).containsExactly("Text.:true", "From the file.:true");
  }

  @Test
  void aFileOfAnAlreadyPublishedVersionIsSearchableAtOnce() {
    ItemId item = items.published("Text.");
    StoredFile file = file(item, 1);

    indexFile(file, "From the file.");

    assertThat(chunks(item)).containsExactly("From the file.:true");
  }

  @Test
  void reindexingTheTextKeepsTheFileChunksAndReindexingAFileKeepsTheText() {
    ItemId item = items.published("Text.");
    StoredFile file = file(item, 1);
    indexText(item, "Text.");
    indexFile(file, "Old file text.");

    indexText(item, "New text.");
    indexFile(file, "New file text.", "More.");
    indexFile(file, "New file text.", "More.");

    assertThat(chunks(item)).containsExactly("New text.:true", "New file text.:true", "More.:true");
    assertThat(index.indexedItems()).contains(item);
  }

  @Test
  void anItemWithOnlyFileChunksStillNeedsItsTextIndexed() {
    ItemId item = items.published("Text.");
    indexFile(file(item, 1), "From the file.");

    assertThat(index.indexedItems()).doesNotContain(item);
  }

  @Test
  void newAccessRulesReachTheFileChunksToo() {
    ItemId item = items.draft("Text.");
    indexFile(file(item, 1), "From the file.");

    index.updateAccess(
        item,
        AccessPolicy.of(
            Visibility.DEPARTMENT,
            Classification.RESTRICTED,
            source.facts(item).orElseThrow().policy().ownerDepartment()));

    assertThat(
            jdbc.queryForList(
                "SELECT classification FROM chunk WHERE item_id = ?", String.class, item.value()))
        .containsExactly("RESTRICTED");
  }

  @Test
  void removingAFilesItemRemovesItsRecordsJobsAndChunks() {
    ItemId item = items.draft("Text.");
    StoredFile file = file(item, 1);
    jobs.create(UUID.randomUUID(), item, file.id());
    indexFile(file, "From the file.");

    jdbc.update("DELETE FROM knowledge_item WHERE id = ?", item.value());

    assertThat(files.find(file.id())).isEmpty();
    assertThat(jobs.forItem(item)).isEmpty();
    assertThat(chunks(item)).isEmpty();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM chunk WHERE file_id = ?", Integer.class, file.id()))
        .isZero();
  }
}
