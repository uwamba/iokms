package rw.ulk.iokms.ingestion.adapter.out.embedding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.shared.domain.ModelUnavailable;

class OllamaEmbedderTest {

  private static final EmbeddingSettings SETTINGS =
      new EmbeddingSettings(
          URI.create("http://ollama:11434"), "nomic-embed-text", 3, Duration.ofSeconds(5));

  private final RestClient.Builder builder = RestClient.builder().baseUrl("http://ollama:11434");
  private final MockRestServiceServer ollama = MockRestServiceServer.bindTo(builder).build();
  private final OllamaEmbedder embedder = new OllamaEmbedder(builder.build(), SETTINGS);

  @Test
  void textsAreSentInOneCallAndComeBackAsVectorsInOrder() {
    ollama
        .expect(requestTo("http://ollama:11434/api/embed"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            content().json("{\"model\":\"nomic-embed-text\",\"input\":[\"one\",\"two\"]}", true))
        .andRespond(
            withSuccess(
                "{\"model\":\"nomic-embed-text\",\"embeddings\":[[0.1,0.2,0.3],[1,2,3]]}",
                MediaType.APPLICATION_JSON));

    List<Vector> vectors = embedder.embed(List.of("one", "two"));

    assertThat(vectors)
        .containsExactly(
            new Vector(new float[] {0.1f, 0.2f, 0.3f}), new Vector(new float[] {1f, 2f, 3f}));
    assertThat(embedder.model()).isEqualTo("nomic-embed-text");
    ollama.verify();
  }

  @Test
  void noTextsMeansNoCall() {
    assertThat(embedder.embed(List.of())).isEmpty();
    ollama.verify();
  }

  @Test
  void aVectorOfTheWrongSizeIsRefused() {
    ollama
        .expect(requestTo("http://ollama:11434/api/embed"))
        .andRespond(withSuccess("{\"embeddings\":[[0.1,0.2]]}", MediaType.APPLICATION_JSON));

    assertThatThrownBy(() -> embedder.embed(List.of("one")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("model nomic-embed-text gave 2 dimensions; the index needs 3");
  }

  @Test
  void anAnswerWithoutEmbeddingsIsAFailure() {
    ollama
        .expect(requestTo("http://ollama:11434/api/embed"))
        .andRespond(withSuccess("{\"error\":\"model not found\"}", MediaType.APPLICATION_JSON));

    assertThatThrownBy(() -> embedder.embed(List.of("one")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("the model gave no embeddings");
  }

  @Test
  void aServerErrorIsAFailureSoTheJobIsRetried() {
    ollama.expect(requestTo("http://ollama:11434/api/embed")).andRespond(withServerError());

    assertThatThrownBy(() -> embedder.embed(List.of("one")))
        .isInstanceOf(ModelUnavailable.class)
        .hasMessage(ModelUnavailable.MESSAGE)
        .hasCauseInstanceOf(HttpServerErrorException.class);
  }

  @Test
  void aModelThatCannotBeReachedIsUnavailableSoTheQuestionAnswers503() {
    ollama
        .expect(requestTo("http://ollama:11434/api/embed"))
        .andRespond(withException(new IOException("Connection refused")));

    assertThatThrownBy(() -> embedder.embed(List.of("one")))
        .isInstanceOf(ModelUnavailable.class)
        .hasRootCauseMessage("Connection refused");
  }
}
