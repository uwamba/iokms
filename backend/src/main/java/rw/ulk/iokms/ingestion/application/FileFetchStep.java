package rw.ulk.iokms.ingestion.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.knowledge.application.ItemFacts;
import rw.ulk.iokms.knowledge.application.PublishedSource;

/**
 * Step 1 for a file: loads the file's record and the item's title and access rules. If either is
 * gone, for example because the item was deleted, there is nothing to index and the run ends.
 */
@Component
public class FileFetchStep implements FileStep {

  private final ItemFiles files;
  private final PublishedSource source;

  public FileFetchStep(ItemFiles files, PublishedSource source) {
    this.files = files;
    this.source = source;
  }

  @Override
  public StepName name() {
    return StepName.FETCH;
  }

  @Override
  public void execute(IngestionContext context) {
    UUID fileId =
        context.fileId().orElseThrow(() -> new IllegalStateException("a file run needs a file"));
    Optional<StoredFile> file = files.find(fileId);
    Optional<ItemFacts> facts = source.facts(context.item());
    if (file.isEmpty() || facts.isEmpty()) {
      context.finish();
      return;
    }
    context.file(file.get());
    context.facts(facts.get());
  }
}
