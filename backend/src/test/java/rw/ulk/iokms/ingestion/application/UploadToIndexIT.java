package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.RedisAvailable;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.jobs.application.JobWorker;
import rw.ulk.iokms.jobs.application.OutboxRelay;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.Conflict;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * The whole way from an upload to searchable chunks, on the real database, Redis, file folder and
 * Tika, with a fake model: upload, outbox, relay, queue, worker, the file pipeline, and approval.
 */
@IntegrationTest
@ExtendWith(RedisAvailable.class)
@Import({PublishedItems.class, FakeEmbedding.class})
class UploadToIndexIT {

  private static final Duration WAIT = Duration.ofMillis(200);

  @Autowired private PublishedItems items;
  @Autowired private FileUploads uploads;
  @Autowired private IngestionQueries queries;
  @Autowired private OutboxRelay relay;
  @Autowired private JobWorker worker;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private StringRedisTemplate redis;

  @BeforeEach
  void world() {
    jdbc.update("UPDATE outbox_event SET sent_at = now() WHERE sent_at IS NULL");
    redis.delete(redis.keys("iokms:jobs*"));
    items.freshDepartment();
  }

  /** Relays the outbox, then runs jobs until the queue is empty; returns how many ran. */
  private int runJobs() {
    relay.relayBatch();
    int ran = 0;
    while (worker.runOnce(WAIT)) {
      ran++;
    }
    return ran;
  }

  /** Runs jobs, letting delayed retries come back at once, until nothing is left. */
  private void runJobsWithRetries() {
    for (int round = 0; round < JobWorker.MAX_ATTEMPTS; round++) {
      runJobs();
      redis.opsForZSet().removeRange("iokms:jobs:delayed", 0, -1);
    }
  }

  private static byte[] pdf(String... lines) throws IOException {
    try (PDDocument document = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDPage page = new PDPage();
      document.addPage(page);
      try (PDPageContentStream content = new PDPageContentStream(document, page)) {
        content.beginText();
        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
        content.setLeading(30);
        content.newLineAtOffset(50, 700);
        for (String line : lines) {
          content.showText(line);
          content.newLine();
        }
        content.endText();
      }
      document.save(out);
      return out.toByteArray();
    }
  }

  private static UploadedFile upload(String name, byte[] bytes) {
    return new UploadedFile() {
      @Override
      public String name() {
        return name;
      }

      @Override
      public long size() {
        return bytes.length;
      }

      @Override
      public InputStream open() {
        return new ByteArrayInputStream(bytes);
      }
    };
  }

  private List<String> chunks(ItemId id) {
    return jdbc.queryForList(
        "SELECT text || ' :' || published FROM chunk WHERE item_id = ? AND file_id IS NOT NULL"
            + " ORDER BY position",
        String.class,
        id.value());
  }

  @Test
  void anUploadedPdfIsIndexedThenSearchableOnceApproved() throws IOException {
    ItemId item = items.draft("Text.");

    UploadReceipt receipt =
        uploads.upload(items.author(), item, upload("runbook.pdf", pdf("Restore the backup.")));
    assertThat(queries.job(items.author(), receipt.jobId()).status())
        .isEqualTo(IngestionStatus.QUEUED);
    runJobs();

    IngestionJobView done = queries.job(items.author(), receipt.jobId());
    assertThat(done.status()).isEqualTo(IngestionStatus.SUCCEEDED);
    assertThat(done.chunkCount()).isEqualTo(1);
    assertThat(done.attempts()).isEqualTo(1);
    assertThat(chunks(item))
        .singleElement()
        .satisfies(chunk ->
            assertThat(chunk)
                .startsWith("Core database recovery › runbook.pdf")
                .contains("Restore the backup.")
                .endsWith(" :false"));

    items.approve(item);
    runJobs();

    assertThat(chunks(item)).singleElement().satisfies(c -> assertThat(c).endsWith(" :true"));
    assertThat(
            jdbc.queryForObject(
                "SELECT model FROM chunk WHERE item_id = ? AND file_id IS NOT NULL",
                String.class,
                item.value()))
        .isEqualTo(FakeEmbedding.MODEL);
    assertThat(queries.forItem(items.author(), item))
        .extracting(IngestionJobView::id)
        .containsExactly(receipt.jobId());
  }

  @Test
  void aDamagedFileEndsInDeadLetterWithPlainWordsAndNoChunks() throws IOException {
    ItemId item = items.draft("Text.");
    byte[] damaged = Arrays.copyOf(pdf("Restore the backup."), 400);

    UploadReceipt receipt = uploads.upload(items.author(), item, upload("runbook.pdf", damaged));
    runJobsWithRetries();

    IngestionJobView job = queries.job(items.author(), receipt.jobId());
    assertThat(job.status()).isEqualTo(IngestionStatus.DEAD_LETTER);
    assertThat(job.error()).doesNotContain("Exception").doesNotContain("at rw.");
    assertThat(chunks(item)).isEmpty();
  }

  @Test
  void aPublishedItemTakesNoFilesAndAStrangerSeesNoJob() throws IOException {
    ItemId published = items.published("Text.");
    byte[] file = pdf("Text.");

    assertThatThrownBy(() -> uploads.upload(items.author(), published, upload("a.pdf", file)))
        .isInstanceOf(Conflict.class);

    ItemId draft = items.draft("Text.");
    UploadReceipt receipt = uploads.upload(items.author(), draft, upload("a.pdf", file));
    SignedInUser stranger =
        new SignedInUser(new UserId("kc-stranger"), "eve", "Eve", Set.of("reader"), Set.of());
    assertThatThrownBy(() -> queries.job(stranger, receipt.jobId())).isInstanceOf(NotFound.class);
  }
}
