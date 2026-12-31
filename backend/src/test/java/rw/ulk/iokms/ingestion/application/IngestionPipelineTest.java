package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.ingestion.application.IngestionWorld.ORGANIZATION;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.ingestion.domain.Chunk;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.jobs.application.JobRefused;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.domain.ItemId;

class IngestionPipelineTest {

  private final IngestionWorld world = new IngestionWorld();
  private final ItemId item = new ItemId(java.util.UUID.randomUUID());

  private IngestionContext run(OptionalInt version) {
    IngestionContext context = new IngestionContext(item, version);
    world.pipeline.run(context);
    return context;
  }

  /** A step that records its name when it runs; it can end the run. */
  private record Recording(StepName name, List<StepName> ran, boolean finishes)
      implements IngestionStep {
    @Override
    public void execute(IngestionContext context) {
      ran.add(name);
      if (finishes) {
        context.finish();
      }
    }
  }

  @Test
  void stepsRunInTheSpecsOrderWhateverOrderTheyAreGivenIn() {
    List<StepName> ran = new ArrayList<>();
    List<IngestionStep> steps =
        List.of(StepName.values()).reversed().stream()
            .map(name -> (IngestionStep) new Recording(name, ran, false))
            .toList();

    new IngestionPipeline(steps).run(new IngestionContext(item, OptionalInt.empty()));

    assertThat(ran).containsExactly(StepName.values());
  }

  @Test
  void aStepCanEndTheRun() {
    List<StepName> ran = new ArrayList<>();
    IngestionPipeline pipeline =
        new IngestionPipeline(
            List.of(
                new Recording(StepName.FETCH, ran, true),
                new Recording(StepName.PARSE, ran, false)));

    pipeline.run(new IngestionContext(item, OptionalInt.empty()));

    assertThat(ran).containsExactly(StepName.FETCH);
  }

  @Test
  void twoStepsWithOneNameAreRefused() {
    List<StepName> ran = new ArrayList<>();
    List<IngestionStep> twice =
        List.of(
            new Recording(StepName.PARSE, ran, false), new Recording(StepName.PARSE, ran, false));

    assertThatThrownBy(() -> new IngestionPipeline(twice))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("two steps named PARSE");
  }

  @Test
  void aPublishedVersionIsStoredAsChunksWithVectorsModelAndAccessCopy() {
    PublishedContent published =
        world.publish(item, 1, "Restore the nightly backup.", ORGANIZATION);

    run(OptionalInt.of(1));

    IndexedVersion version = world.index.versions.get(item);
    assertThat(version)
        .isEqualTo(new IndexedVersion(item, published.versionId(), 1, ORGANIZATION, "fake-embed"));
    assertThat(world.index.entries.get(item))
        .singleElement()
        .satisfies(entry -> {
          assertThat(entry.chunk())
              .isEqualTo(
                  new Chunk(
                      0,
                      "Core database recovery\n\nSystem: Core DB\n\n"
                          + "Restore the nightly backup."));
          assertThat(entry.vector().values()[0]).isEqualTo(entry.chunk().text().length());
        });
  }

  @Test
  void runningTwiceLeavesTheSameChunks() {
    world.publish(item, 1, "Restore the nightly backup.", ORGANIZATION);

    run(OptionalInt.of(1));
    List<IndexEntry> first = world.index.entries.get(item);
    run(OptionalInt.of(1));

    assertThat(world.index.entries.get(item)).isEqualTo(first);
  }

  @Test
  void aJobForAnOlderVersionDoesNothing() {
    world.publish(item, 2, "Newer text.", ORGANIZATION);

    IngestionContext context = run(OptionalInt.of(1));

    assertThat(context.finished()).isTrue();
    assertThat(world.index.replaced).isZero();
    assertThat(world.embedder.batchSizes).isEmpty();
  }

  @Test
  void aJobWithoutAVersionIndexesWhateverIsPublished() {
    world.publish(item, 3, "Text.", ORGANIZATION);

    run(OptionalInt.empty());

    assertThat(world.index.versions).containsKey(item);
  }

  @Test
  void anItemThatIsNoLongerPublishedLosesItsChunks() {
    world.publish(item, 1, "Text.", ORGANIZATION);
    run(OptionalInt.of(1));
    world.source.published.remove(item);

    run(OptionalInt.of(1));

    assertThat(world.index.versions).doesNotContainKey(item);
  }

  @Test
  void aDocumentOverTheLimitIsRefusedBeforeAnyEmbedding() {
    world.publish(item, 1, "x".repeat(5000), ORGANIZATION);

    assertThatThrownBy(() -> run(OptionalInt.of(1)))
        .isInstanceOf(JobRefused.class)
        .hasMessageStartingWith("The document has 5")
        .hasMessageEndingWith("characters; the limit is 5000");
    assertThat(world.embedder.batchSizes).isEmpty();
    assertThat(world.index.replaced).isZero();
  }

  @Test
  void chunksAreEmbeddedInBatches() {
    String text =
        IntStream.range(0, 40)
            .mapToObj(i -> "Paragraph number " + i + " says something useful about restoring.")
            .collect(Collectors.joining("\n\n"));
    world.publish(item, 1, text, ORGANIZATION);

    run(OptionalInt.of(1));

    int chunks = world.index.entries.get(item).size();
    assertThat(world.embedder.batchSizes)
        .allSatisfy(size -> assertThat(size).isLessThanOrEqualTo(16));
    assertThat(world.embedder.batchSizes.stream().mapToInt(Integer::intValue).sum())
        .isEqualTo(chunks);
    assertThat(world.embedder.batchSizes.get(0)).isEqualTo(16);
    assertThat(world.index.entries.get(item))
        .extracting(entry -> entry.chunk().position())
        .containsExactly(IntStream.range(0, chunks).boxed().toArray(Integer[]::new));
  }

  @Test
  void aModelThatGivesTheWrongNumberOfVectorsFailsTheRun() {
    world.publish(item, 1, "Text.", ORGANIZATION);
    world.embedder.dropOne = true;

    assertThatThrownBy(() -> run(OptionalInt.of(1)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("the model gave 0 vectors for 1 texts");
    assertThat(world.index.replaced).isZero();
  }

  @Test
  void theIndexStepNeedsAVectorForEveryChunk() {
    world.publish(item, 1, "Text.", ORGANIZATION);
    IngestionContext context = new IngestionContext(item, OptionalInt.empty());
    new FetchStep(world.source, world.index).execute(context);
    new ParseStep().execute(context);
    new ChunkStep(world.settings).execute(context);

    assertThatThrownBy(() -> new IndexStep(world.index, world.embedder).execute(context))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("every chunk needs a vector");
  }

  @Test
  void stepsAfterFetchNeedTheFetchedContent() {
    IngestionContext context = new IngestionContext(item, OptionalInt.empty());

    assertThatThrownBy(() -> new ParseStep().execute(context))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("no content fetched");
  }

  @Test
  void eachStepHasItsName() {
    assertThat(
            List.of(
                new FetchStep(world.source, world.index).name(),
                new ParseStep().name(),
                new ScreenStep(world.settings).name(),
                new ChunkStep(world.settings).name(),
                new EmbedStep(world.embedder, world.settings).name(),
                new IndexStep(world.index, world.embedder).name()))
        .containsExactly(StepName.values());
  }
}
