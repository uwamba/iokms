package rw.ulk.iokms.ingestion.adapter.out.embedding;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class EmbeddingConfigTest {

  @Test
  void theEmbedderUsesTheConfiguredModel() {
    EmbeddingSettings settings =
        new EmbeddingSettings(
            URI.create("http://localhost:11434"), "m", 768, Duration.ofSeconds(1));

    OllamaEmbedder embedder = new EmbeddingConfig().ollamaEmbedder(RestClient.builder(), settings);

    assertThat(embedder.model()).isEqualTo("m");
  }
}
