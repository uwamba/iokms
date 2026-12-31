package rw.ulk.iokms.assistant.adapter.out.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import rw.ulk.iokms.assistant.domain.Prompt;
import rw.ulk.iokms.shared.domain.ModelUnavailable;

class OllamaChatModelTest {

  private static final ChatSettings SETTINGS =
      new ChatSettings(
          URI.create("http://ollama:11434"), "qwen2.5:3b", Duration.ofSeconds(5), 0.1, 4096);
  private static final Prompt PROMPT = new Prompt("Rules.", "<question>\nHow?\n</question>");

  private final RestClient.Builder builder = RestClient.builder().baseUrl("http://ollama:11434");
  private final MockRestServiceServer ollama = MockRestServiceServer.bindTo(builder).build();
  private final OllamaChatModel model =
      new OllamaChatModel(
          builder.build(),
          new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false),
          SETTINGS);
  private final List<String> tokens = new ArrayList<>();

  private static String line(String content, boolean done) {
    return "{\"model\":\"qwen2.5:3b\",\"message\":{\"role\":\"assistant\",\"content\":\""
        + content
        + "\"},\"done\":"
        + done
        + ",\"eval_count\":3}\n";
  }

  private void answers(String body) {
    ollama
        .expect(requestTo("http://ollama:11434/api/chat"))
        .andRespond(withSuccess(body, MediaType.APPLICATION_NDJSON));
  }

  @Test
  void thePromptIsSentAsSystemAndUserMessagesAndTheWordsArriveInOrder() {
    ollama
        .expect(requestTo("http://ollama:11434/api/chat"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            content()
                .json(
                    """
                    {"model":"qwen2.5:3b","stream":true,
                     "messages":[{"role":"system","content":"Rules."},
                                 {"role":"user","content":"<question>\\nHow?\\n</question>"}],
                     "options":{"temperature":0.1,"num_ctx":4096}}\
                    """,
                    true))
        .andRespond(
            withSuccess(
                line("Switch ", false) + "\n" + line("the MX [1].", false) + line("", true),
                MediaType.APPLICATION_NDJSON));

    model.stream(PROMPT, tokens::add);

    assertThat(tokens).containsExactly("Switch ", "the MX [1].");
    ollama.verify();
  }

  @Test
  void readingStopsAtTheDoneLine() {
    answers(line("Yes.", true) + line("ignored", false));

    model.stream(PROMPT, tokens::add);

    assertThat(tokens).containsExactly("Yes.");
  }

  @Test
  void anErrorLineFromTheModelIsReportedAsUnavailable() {
    answers(line("Switch ", false) + "{\"error\":\"model runner crashed\"}\n");

    assertThatThrownBy(() -> model.stream(PROMPT, tokens::add))
        .isInstanceOf(ModelUnavailable.class)
        .hasMessage(ModelUnavailable.MESSAGE)
        .hasRootCauseMessage("model runner crashed");
    assertThat(tokens).containsExactly("Switch ");
  }

  @Test
  void anAnswerThatEndsBeforeItIsDoneIsReportedAsUnavailable() {
    answers(line("Switch ", false));

    assertThatThrownBy(() -> model.stream(PROMPT, tokens::add))
        .isInstanceOf(ModelUnavailable.class)
        .hasRootCauseMessage("the answer ended before it was done");
  }

  @Test
  void aServerErrorIsReportedAsUnavailable() {
    ollama.expect(requestTo("http://ollama:11434/api/chat")).andRespond(withServerError());

    assertThatThrownBy(() -> model.stream(PROMPT, tokens::add))
        .isInstanceOf(ModelUnavailable.class)
        .hasRootCauseMessage("the model answered 500 INTERNAL_SERVER_ERROR");
    assertThat(tokens).isEmpty();
  }

  @Test
  void aModelThatCannotBeReachedIsReportedAsUnavailable() {
    ollama
        .expect(requestTo("http://ollama:11434/api/chat"))
        .andRespond(withException(new IOException("Connection refused")));

    assertThatThrownBy(() -> model.stream(PROMPT, tokens::add))
        .isInstanceOf(ModelUnavailable.class)
        .hasRootCauseMessage("Connection refused");
  }
}
