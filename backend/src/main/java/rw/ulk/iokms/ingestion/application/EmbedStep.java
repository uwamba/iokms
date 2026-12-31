package rw.ulk.iokms.ingestion.application;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.Chunk;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.ingestion.domain.Vector;

/** Step 5: asks the local model for one vector per chunk, a batch at a time. */
@Component
public class EmbedStep implements TextStep, FileStep {

  private final Embedder embedder;
  private final int batchSize;

  public EmbedStep(Embedder embedder, IngestionSettings settings) {
    this.embedder = embedder;
    this.batchSize = settings.embedBatchSize();
  }

  @Override
  public StepName name() {
    return StepName.EMBED;
  }

  @Override
  public void execute(IngestionContext context) {
    List<String> texts = context.chunks().stream().map(Chunk::text).toList();
    List<Vector> vectors = new ArrayList<>(texts.size());
    for (int from = 0; from < texts.size(); from += batchSize) {
      List<String> batch = texts.subList(from, Math.min(texts.size(), from + batchSize));
      List<Vector> embedded = embedder.embed(batch);
      if (embedded.size() != batch.size()) {
        throw new IllegalStateException(
            "the model gave " + embedded.size() + " vectors for " + batch.size() + " texts");
      }
      vectors.addAll(embedded);
    }
    context.vectors(vectors);
  }
}
