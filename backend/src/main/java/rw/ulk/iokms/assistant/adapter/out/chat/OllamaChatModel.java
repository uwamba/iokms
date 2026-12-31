package rw.ulk.iokms.assistant.adapter.out.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import rw.ulk.iokms.assistant.application.ChatModel;
import rw.ulk.iokms.assistant.domain.Prompt;
import rw.ulk.iokms.shared.domain.ModelUnavailable;

/**
 * Streams an answer from Ollama's {@code /api/chat}: one JSON object per line, each with a piece of
 * the answer, the last one marked {@code done}.
 */
public class OllamaChatModel implements ChatModel {

  record Message(String role, String content) {}

  record ChatRequest(
      String model, List<Message> messages, boolean stream, Map<String, Object> options) {}

  /** One line of Ollama's streamed answer. */
  record ChatLine(Message message, boolean done, String error) {

    /** The words this line adds; empty for the final line, which carries only statistics. */
    String text() {
      return message == null || message.content() == null ? "" : message.content();
    }
  }

  private final RestClient http;
  private final ObjectMapper json;
  private final ChatSettings settings;

  OllamaChatModel(RestClient http, ObjectMapper json, ChatSettings settings) {
    this.http = http;
    this.json = json;
    this.settings = settings;
  }

  @Override
  public void stream(Prompt prompt, Consumer<String> tokens) {
    ChatRequest request =
        new ChatRequest(
            settings.model(),
            List.of(new Message("system", prompt.system()), new Message("user", prompt.user())),
            true,
            Map.of("temperature", settings.temperature(), "num_ctx", settings.contextTokens()));
    try {
      http.post()
          .uri("/api/chat")
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .exchange((sent, response) -> {
            if (response.getStatusCode().isError()) {
              throw unavailable("the model answered " + response.getStatusCode());
            }
            read(
                new BufferedReader(
                    new InputStreamReader(response.getBody(), StandardCharsets.UTF_8)),
                tokens);
            return null;
          });
    } catch (RestClientException e) {
      throw new ModelUnavailable(e);
    }
  }

  private void read(BufferedReader lines, Consumer<String> tokens) throws IOException {
    try (lines) {
      for (String line = lines.readLine(); line != null; line = lines.readLine()) {
        if (!line.isBlank() && handled(json.readValue(line, ChatLine.class), tokens)) {
          return;
        }
      }
    }
    throw unavailable("the answer ended before it was done");
  }

  /**
   * @return true once the model says the answer is done
   */
  private static boolean handled(ChatLine line, Consumer<String> tokens) {
    if (line.error() != null) {
      throw unavailable(line.error());
    }
    if (!line.text().isEmpty()) {
      tokens.accept(line.text());
    }
    return line.done();
  }

  private static ModelUnavailable unavailable(String reason) {
    return new ModelUnavailable(new IllegalStateException(reason));
  }
}
