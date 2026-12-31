package rw.ulk.iokms.ingestion.adapter.out.embedding;

import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rw.ulk.iokms.ingestion.application.Embedder;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.shared.domain.ModelUnavailable;

/**
 * Embeds with a local Ollama model over its HTTP API ({@code POST /api/embed}), with a plain HTTP
 * client as the plan decided. Nothing leaves the organization (spec D8 §2).
 */
public class OllamaEmbedder implements Embedder {

  /** The request body of {@code /api/embed}. */
  record EmbedRequest(String model, List<String> input) {}

  /** The answer of {@code /api/embed}: one list of numbers per input. */
  record EmbedResponse(List<List<Float>> embeddings) {}

  private final RestClient http;
  private final EmbeddingSettings settings;

  OllamaEmbedder(RestClient http, EmbeddingSettings settings) {
    this.http = http;
    this.settings = settings;
  }

  @Override
  public String model() {
    return settings.model();
  }

  @Override
  public List<Vector> embed(List<String> texts) {
    if (texts.isEmpty()) {
      return List.of();
    }
    EmbedResponse response;
    try {
      response =
          http.post()
              .uri("/api/embed")
              .contentType(MediaType.APPLICATION_JSON)
              .body(new EmbedRequest(settings.model(), texts))
              .retrieve()
              .body(EmbedResponse.class);
    } catch (RestClientException e) {
      throw new ModelUnavailable(e);
    }
    if (response == null || response.embeddings() == null) {
      throw new IllegalStateException("the model gave no embeddings");
    }
    return response.embeddings().stream().map(this::vector).toList();
  }

  private Vector vector(List<Float> numbers) {
    if (numbers.size() != settings.dimensions()) {
      throw new IllegalStateException(
          "model "
              + settings.model()
              + " gave "
              + numbers.size()
              + " dimensions; the index needs "
              + settings.dimensions());
    }
    float[] values = new float[numbers.size()];
    for (int i = 0; i < values.length; i++) {
      values[i] = numbers.get(i);
    }
    return new Vector(values);
  }
}
