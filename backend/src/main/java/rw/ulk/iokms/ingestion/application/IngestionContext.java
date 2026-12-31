package rw.ulk.iokms.ingestion.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import rw.ulk.iokms.ingestion.domain.Chunk;
import rw.ulk.iokms.ingestion.domain.Section;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.knowledge.application.ItemFacts;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * What the steps of one pipeline run share (spec D3 §3): each step reads what earlier steps left
 * and adds its own part. A step can also end the run early, for example when there is nothing left
 * to index.
 */
// The spec's IngestionContext (D3 §3): a holder the steps fill in turn, so data and accessors are
// its whole job
@SuppressWarnings("PMD.TooManyMethods")
public final class IngestionContext {

  private final ItemId item;
  private final OptionalInt expectedVersion;
  private final UUID fileId;
  private final Consumer<StepName> listener;
  private PublishedContent content;
  private List<Section> sections = List.of();
  private List<Chunk> chunks = List.of();
  private List<Vector> vectors = List.of();
  private StoredFile file;
  private ItemFacts facts;
  private boolean finished;

  /**
   * @param item the item to index
   * @param expectedVersion the version the job was made for; empty for "whatever is published"
   */
  public IngestionContext(ItemId item, OptionalInt expectedVersion) {
    this(item, expectedVersion, null, step -> {});
  }

  private IngestionContext(
      ItemId item, OptionalInt expectedVersion, UUID fileId, Consumer<StepName> listener) {
    this.item = Objects.requireNonNull(item, "item");
    this.expectedVersion = Objects.requireNonNull(expectedVersion, "expectedVersion");
    this.fileId = fileId;
    this.listener = Objects.requireNonNull(listener, "listener");
  }

  /**
   * A run for one file of the item.
   *
   * @param listener told each step as the run reaches it, so users can follow the job
   */
  public static IngestionContext forFile(ItemId item, UUID fileId, Consumer<StepName> listener) {
    return new IngestionContext(
        item, OptionalInt.empty(), Objects.requireNonNull(fileId, "fileId"), listener);
  }

  public ItemId item() {
    return item;
  }

  public OptionalInt expectedVersion() {
    return expectedVersion;
  }

  /** The file this run is for; a text run has none. */
  public Optional<UUID> fileId() {
    return Optional.ofNullable(fileId);
  }

  public StoredFile requireFile() {
    return Optional.ofNullable(file)
        .orElseThrow(() -> new IllegalStateException("no file fetched"));
  }

  public void file(StoredFile fetched) {
    this.file = Objects.requireNonNull(fetched, "fetched");
  }

  public ItemFacts requireFacts() {
    return Optional.ofNullable(facts)
        .orElseThrow(() -> new IllegalStateException("no item facts fetched"));
  }

  public void facts(ItemFacts fetched) {
    this.facts = Objects.requireNonNull(fetched, "fetched");
  }

  /** Called by the pipeline before each step. */
  void reached(StepName step) {
    listener.accept(step);
  }

  public Optional<PublishedContent> content() {
    return Optional.ofNullable(content);
  }

  /** The content a later step needs; a step that runs without it is a programming error. */
  public PublishedContent requireContent() {
    return content().orElseThrow(() -> new IllegalStateException("no content fetched"));
  }

  public void content(PublishedContent fetched) {
    this.content = Objects.requireNonNull(fetched, "fetched");
  }

  public List<Section> sections() {
    return sections;
  }

  public void sections(List<Section> parsed) {
    this.sections = List.copyOf(parsed);
  }

  public List<Chunk> chunks() {
    return chunks;
  }

  public void chunks(List<Chunk> split) {
    this.chunks = List.copyOf(split);
  }

  public List<Vector> vectors() {
    return vectors;
  }

  public void vectors(List<Vector> embedded) {
    this.vectors = List.copyOf(embedded);
  }

  /** Each chunk paired with its vector, in order. */
  public List<IndexEntry> entries() {
    if (chunks.size() != vectors.size()) {
      throw new IllegalStateException("every chunk needs a vector");
    }
    List<IndexEntry> entries = new ArrayList<>(chunks.size());
    for (int i = 0; i < chunks.size(); i++) {
      entries.add(new IndexEntry(chunks.get(i), vectors.get(i)));
    }
    return entries;
  }

  public boolean finished() {
    return finished;
  }

  /** Ends the run: the remaining steps are skipped. */
  public void finish() {
    this.finished = true;
  }
}
