package rw.ulk.iokms.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import rw.ulk.iokms.ingestion.domain.ChunkSettings;

class IngestionSettingsTest {

  @Test
  void theChunkSettingsComeFromTheSizes() {
    assertThat(new IngestionSettings(1500, 200, 10, 1).chunkSettings())
        .isEqualTo(new ChunkSettings(1500, 200));
  }

  @Test
  void limitsMustBePositive() {
    assertThatThrownBy(() -> new IngestionSettings(1500, 200, 0, 16))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("maxDocumentChars must be positive: 0");
    assertThatThrownBy(() -> new IngestionSettings(1500, 200, 10, 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("embedBatchSize must be positive: 0");
  }
}
