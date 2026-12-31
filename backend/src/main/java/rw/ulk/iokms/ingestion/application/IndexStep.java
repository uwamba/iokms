package rw.ulk.iokms.ingestion.application;

import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.knowledge.application.PublishedContent;

/**
 * Step 6: stores the chunks with their vectors, the model's name and a copy of the access rules,
 * replacing whatever the item had before.
 */
@Component
public class IndexStep implements TextStep {

  private final ChunkIndex index;
  private final Embedder embedder;

  public IndexStep(ChunkIndex index, Embedder embedder) {
    this.index = index;
    this.embedder = embedder;
  }

  @Override
  public StepName name() {
    return StepName.INDEX;
  }

  @Override
  public void execute(IngestionContext context) {
    PublishedContent content = context.requireContent();
    index.replace(
        new IndexedVersion(
            content.item(),
            content.versionId(),
            content.versionNumber(),
            content.policy(),
            embedder.model()),
        context.entries());
  }
}
