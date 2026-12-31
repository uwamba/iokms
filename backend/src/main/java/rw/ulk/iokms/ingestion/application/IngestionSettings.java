package rw.ulk.iokms.ingestion.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import rw.ulk.iokms.ingestion.domain.ChunkSettings;

/**
 * Ingestion settings, under {@code iokms.ingestion} (spec D7 §2: settings, not code).
 *
 * @param maxChars the longest chunk, in characters
 * @param overlapChars how much of a chunk is repeated at the start of the next one
 * @param maxDocumentChars the longest text the Screen step accepts
 * @param embedBatchSize how many chunks go to the model in one call
 */
@ConfigurationProperties("iokms.ingestion")
public record IngestionSettings(
    @DefaultValue("1500") int maxChars,
    @DefaultValue("200") int overlapChars,
    @DefaultValue("2000000") int maxDocumentChars,
    @DefaultValue("16") int embedBatchSize) {

  public IngestionSettings {
    if (maxDocumentChars <= 0) {
      throw new IllegalArgumentException("maxDocumentChars must be positive: " + maxDocumentChars);
    }
    if (embedBatchSize <= 0) {
      throw new IllegalArgumentException("embedBatchSize must be positive: " + embedBatchSize);
    }
  }

  public ChunkSettings chunkSettings() {
    return new ChunkSettings(maxChars, overlapChars);
  }
}
