package rw.ulk.iokms.ingestion.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ChunkSettingsTest {

  @Test
  void theDefaultsAreAccepted() {
    ChunkSettings settings = new ChunkSettings(1500, 200);

    assertThat(settings.maxHeadingChars()).isEqualTo(375);
  }

  @Test
  void theSmallestValuesAreAccepted() {
    assertThat(new ChunkSettings(100, 0).maxChars()).isEqualTo(100);
    assertThat(new ChunkSettings(100, 49).overlapChars()).isEqualTo(49);
  }

  @ParameterizedTest
  @CsvSource({"99, 0, maxChars must be at least 100: 99"})
  void aChunkMustHoldSomeText(int max, int overlap, String message) {
    assertThatThrownBy(() -> new ChunkSettings(max, overlap))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(message);
  }

  @ParameterizedTest
  @CsvSource({"100, -1", "100, 50", "1500, 900"})
  void theOverlapMustBeLessThanHalfAChunk(int max, int overlap) {
    assertThatThrownBy(() -> new ChunkSettings(max, overlap))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("overlapChars must be from 0 to less than half of maxChars: " + overlap);
  }
}
