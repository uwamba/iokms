package rw.ulk.iokms;

import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import rw.ulk.iokms.ingestion.application.Embedder;
import rw.ulk.iokms.ingestion.domain.Vector;

/**
 * Replaces the Ollama model in integration tests with one that gives 768 numbers per text, the size
 * of the chunk column, derived from the text so equal texts get equal vectors.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FakeEmbedding {

  public static final String MODEL = "fake-embed";
  public static final int DIMENSIONS = 768;

  @Bean
  @Primary
  Embedder fakeEmbedder() {
    return new Embedder() {
      @Override
      public String model() {
        return MODEL;
      }

      @Override
      public List<Vector> embed(List<String> texts) {
        return texts.stream().map(FakeEmbedding::vector).toList();
      }
    };
  }

  public static Vector vector(String text) {
    float[] values = new float[DIMENSIONS];
    values[0] = text.length();
    values[1 + Math.floorMod(text.hashCode(), DIMENSIONS - 1)] = 1f;
    return new Vector(values);
  }
}
