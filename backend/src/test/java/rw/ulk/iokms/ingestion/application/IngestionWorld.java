package rw.ulk.iokms.ingestion.application;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.ingestion.domain.Section;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.knowledge.application.ItemFacts;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/** The ingestion pipeline wired to in-memory ports: real steps, fake storage and model. */
final class IngestionWorld {

  static final DepartmentId IT = DepartmentId.newId();
  static final AccessPolicy ORGANIZATION =
      AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, IT);
  static final AccessPolicy IT_ONLY =
      AccessPolicy.of(Visibility.DEPARTMENT, Classification.CONFIDENTIAL, IT);

  /** Published versions by item. */
  static final class FakeSource implements PublishedSource {
    final Map<ItemId, PublishedContent> published = new HashMap<>();
    final Map<ItemId, ItemFacts> facts = new HashMap<>();

    @Override
    public Optional<PublishedContent> published(ItemId item) {
      return Optional.ofNullable(published.get(item));
    }

    @Override
    public List<ItemId> publishedItems() {
      return List.copyOf(published.keySet());
    }

    @Override
    public Optional<ItemFacts> facts(ItemId item) {
      return Optional.ofNullable(facts.get(item));
    }
  }

  /** Stored chunks by item, replaced as a whole like the real table. */
  static final class FakeIndex implements ChunkIndex {
    final Map<ItemId, IndexedVersion> versions = new HashMap<>();
    final Map<ItemId, List<IndexEntry>> entries = new HashMap<>();
    final Map<UUID, IndexedFile> files = new HashMap<>();
    final Map<UUID, List<IndexEntry>> fileEntries = new HashMap<>();
    int replaced;

    @Override
    public void replace(IndexedVersion version, List<IndexEntry> newEntries) {
      versions.put(version.item(), version);
      entries.put(version.item(), List.copyOf(newEntries));
      replaced++;
    }

    @Override
    public void replaceFile(IndexedFile file, List<IndexEntry> newEntries) {
      files.put(file.fileId(), file);
      fileEntries.put(file.fileId(), List.copyOf(newEntries));
    }

    @Override
    public void remove(ItemId item) {
      versions.remove(item);
      entries.remove(item);
      files.values().removeIf(file -> file.item().equals(item));
    }

    @Override
    public void updateAccess(ItemId item, AccessPolicy policy) {
      IndexedVersion old = versions.get(item);
      if (old != null) {
        versions.put(
            item,
            new IndexedVersion(item, old.versionId(), old.versionNumber(), policy, old.model()));
      }
    }

    @Override
    public Set<ItemId> indexedItems() {
      return new HashSet<>(versions.keySet());
    }
  }

  /** A model whose vector is [text length, batch size]; it can give a wrong count. */
  static final class FakeEmbedder implements Embedder {
    final List<Integer> batchSizes = new ArrayList<>();
    boolean dropOne;

    @Override
    public String model() {
      return "fake-embed";
    }

    @Override
    public List<Vector> embed(List<String> texts) {
      batchSizes.add(texts.size());
      List<Vector> vectors =
          texts.stream()
              .map(text -> new Vector(new float[] {text.length(), texts.size()}))
              .toList();
      return dropOne ? vectors.subList(1, vectors.size()) : vectors;
    }
  }

  /** File records by id. */
  static final class FakeFiles implements ItemFiles {
    final Map<UUID, StoredFile> files = new HashMap<>();

    @Override
    public void save(StoredFile file) {
      files.put(file.id(), file);
    }

    @Override
    public Optional<StoredFile> find(UUID id) {
      return Optional.ofNullable(files.get(id));
    }
  }

  /** File contents by key; can be made unreachable like a file server that is down. */
  static final class FakeStore implements FileStore {
    final Map<String, byte[]> contents = new HashMap<>();
    boolean down;

    @Override
    public long put(String key, InputStream content) throws IOException {
      byte[] bytes = content.readAllBytes();
      contents.put(key, bytes);
      return bytes.length;
    }

    @Override
    public InputStream open(String key) throws IOException {
      if (down) {
        throw new IOException("file server unreachable");
      }
      return new ByteArrayInputStream(contents.get(key));
    }
  }

  /**
   * Reads "type:" from the first line as the detected type, and each later line "# heading" or text
   * as a section.
   */
  static final class FakeParser implements DocumentParser {
    @Override
    public String detect(InputStream content, String fileName) throws IOException {
      String text = new String(content.readAllBytes(), StandardCharsets.UTF_8);
      return text.substring(0, text.indexOf('\n'));
    }

    @Override
    public List<Section> parse(InputStream content, String fileName, int maxChars)
        throws IOException {
      String text = new String(content.readAllBytes(), StandardCharsets.UTF_8);
      List<Section> sections = new ArrayList<>();
      String heading = "";
      for (String line : text.substring(text.indexOf('\n') + 1).split("\n")) {
        if (line.startsWith("# ")) {
          heading = line.substring(2);
        } else {
          sections.add(new Section(heading, line));
        }
      }
      return sections;
    }
  }

  /** Job statuses by id, with every step reached. */
  static final class FakeJobs implements IngestionJobs {
    final Map<UUID, IngestionJobView> jobs = new HashMap<>();
    final List<StepName> steps = new ArrayList<>();

    @Override
    public void create(UUID jobId, ItemId item, UUID fileId) {
      Instant at = Instant.parse("2026-12-30T08:00:00Z");
      jobs.put(
          jobId,
          new IngestionJobView(
              jobId,
              item.value(),
              "runbook.pdf",
              10,
              IngestionStatus.QUEUED,
              null,
              0,
              3,
              null,
              null,
              at,
              at));
    }

    @Override
    public Optional<IngestionJobView> find(UUID jobId) {
      return Optional.ofNullable(jobs.get(jobId));
    }

    @Override
    public List<IngestionJobView> forItem(ItemId item) {
      return jobs.values().stream().filter(job -> job.itemId().equals(item.value())).toList();
    }

    @Override
    public void running(UUID jobId, int attempt) {
      change(jobId, IngestionStatus.RUNNING, attempt, null, null);
    }

    @Override
    public void reached(UUID jobId, StepName step) {
      steps.add(step);
    }

    @Override
    public void succeeded(UUID jobId, int chunkCount) {
      change(jobId, IngestionStatus.SUCCEEDED, jobs.get(jobId).attempts(), null, chunkCount);
    }

    @Override
    public void failed(UUID jobId, String error, boolean willRetry) {
      IngestionStatus status = willRetry ? IngestionStatus.FAILED : IngestionStatus.DEAD_LETTER;
      change(jobId, status, jobs.get(jobId).attempts(), error, null);
    }

    private void change(
        UUID jobId, IngestionStatus status, int attempts, String error, Integer count) {
      IngestionJobView old = jobs.get(jobId);
      jobs.put(
          jobId,
          new IngestionJobView(
              jobId,
              old.itemId(),
              old.fileName(),
              old.sizeBytes(),
              status,
              old.step(),
              attempts,
              old.maxAttempts(),
              error,
              count,
              old.createdAt(),
              old.updatedAt()));
    }
  }

  final IngestionSettings settings = new IngestionSettings(120, 30, 5000, 16);
  final FakeSource source = new FakeSource();
  final FakeIndex index = new FakeIndex();
  final FakeEmbedder embedder = new FakeEmbedder();
  final List<Job> outbox = new ArrayList<>();
  final FakeFiles files = new FakeFiles();
  final FakeStore store = new FakeStore();
  final FakeParser parser = new FakeParser();
  final FakeJobs jobs = new FakeJobs();
  final IngestionPipeline pipeline =
      new IngestionPipeline(
          List.of(
              new IndexStep(index, embedder),
              new FetchStep(source, index),
              new EmbedStep(embedder, settings),
              new ParseStep(),
              new ChunkStep(settings),
              new ScreenStep(settings)));
  final IngestionPipeline filePipeline =
      new IngestionPipeline(
          List.of(
              new FileFetchStep(files, source),
              new FileParseStep(store, parser, settings),
              new ScreenStep(settings),
              new ChunkStep(settings),
              new EmbedStep(embedder, settings),
              new FileIndexStep(index, embedder)));
  final FileUploadedHandler fileHandler = new FileUploadedHandler(filePipeline, jobs);

  /** A file stored for draft version {@code number} of the item, with a queued job. */
  StoredFile storeFile(ItemId item, int number, String content) throws IOException {
    UUID id = UUID.randomUUID();
    String key = "items/" + item.value() + "/" + id + "/runbook.pdf";
    store.put(key, new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    StoredFile file =
        new StoredFile(
            id,
            item,
            UUID.randomUUID(),
            number,
            key,
            "runbook.pdf",
            "application/pdf",
            content.length(),
            "0".repeat(64),
            new UserId("alice"));
    files.save(file);
    source.facts.putIfAbsent(item, new ItemFacts("Core database recovery", IT_ONLY));
    return file;
  }

  /** Publishes version {@code number} of a new or existing item with this content. */
  PublishedContent publish(ItemId item, int number, String content, AccessPolicy policy) {
    PublishedContent published =
        new PublishedContent(
            item,
            UUID.randomUUID(),
            number,
            "Core database recovery",
            content,
            Map.of("system", "Core DB"),
            policy);
    source.published.put(item, published);
    source.facts.put(item, new ItemFacts(published.title(), policy));
    return published;
  }
}
