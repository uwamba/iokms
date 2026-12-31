package rw.ulk.iokms.ingestion.application;

import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.Chunker;
import rw.ulk.iokms.ingestion.domain.StepName;

/** Step 4: splits the sections into chunks with the configured size and overlap. */
@Component
public class ChunkStep implements TextStep, FileStep {

  private final Chunker chunker;

  public ChunkStep(IngestionSettings settings) {
    this.chunker = new Chunker(settings.chunkSettings());
  }

  @Override
  public StepName name() {
    return StepName.CHUNK;
  }

  @Override
  public void execute(IngestionContext context) {
    context.chunks(chunker.split(context.sections()));
  }
}
