package rw.ulk.iokms.ingestion.application;

import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;

/**
 * Step 6 for a file: stores its chunks with their vectors and a copy of the item's access rules,
 * replacing what the file had before. They are searchable only once the file's version is approved.
 */
@Component
public class FileIndexStep implements FileStep {

  private final ChunkIndex index;
  private final Embedder embedder;

  public FileIndexStep(ChunkIndex index, Embedder embedder) {
    this.index = index;
    this.embedder = embedder;
  }

  @Override
  public StepName name() {
    return StepName.INDEX;
  }

  @Override
  public void execute(IngestionContext context) {
    StoredFile file = context.requireFile();
    index.replaceFile(
        new IndexedFile(
            file.item(),
            file.versionId(),
            file.id(),
            file.versionNumber(),
            context.requireFacts().policy(),
            embedder.model()),
        context.entries());
  }
}
