package rw.ulk.iokms.ingestion.application;

import java.util.Optional;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.application.PublishedSource;

/**
 * Step 1: loads the live published version. If the item has none any more, its chunks are removed
 * and the run ends. If a newer version was published after the job was made, the run ends too: the
 * newer version's own job indexes it.
 */
@Component
public class FetchStep implements TextStep {

  private final PublishedSource source;
  private final ChunkIndex index;

  public FetchStep(PublishedSource source, ChunkIndex index) {
    this.source = source;
    this.index = index;
  }

  @Override
  public StepName name() {
    return StepName.FETCH;
  }

  @Override
  public void execute(IngestionContext context) {
    Optional<PublishedContent> published = source.published(context.item());
    if (published.isEmpty()) {
      index.remove(context.item());
      context.finish();
      return;
    }
    int live = published.get().versionNumber();
    if (context.expectedVersion().isPresent() && context.expectedVersion().getAsInt() < live) {
      context.finish();
      return;
    }
    context.content(published.get());
  }
}
