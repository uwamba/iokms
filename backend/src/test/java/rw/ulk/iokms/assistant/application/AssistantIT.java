package rw.ulk.iokms.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.assistant.domain.Prompt;
import rw.ulk.iokms.ingestion.application.IngestionContext;
import rw.ulk.iokms.ingestion.application.IngestionPipeline;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.trust.domain.TrustBadge;

/** The Assistant on the real database and retriever chain, with a model that records its prompt. */
@IntegrationTest
@Transactional
@Import({PublishedItems.class, FakeEmbedding.class, AssistantIT.RecordingModel.class})
class AssistantIT {

  /** Answers every prompt with a citation of passage 1, and keeps the prompts it was given. */
  @TestConfiguration(proxyBeanMethods = false)
  static class RecordingModel {
    static final List<Prompt> PROMPTS = new ArrayList<>();

    @Bean
    @Primary
    ChatModel recordingChatModel() {
      return (prompt, tokens) -> {
        PROMPTS.add(prompt);
        tokens.accept("Use the standby server [1].");
      };
    }
  }

  @Autowired private Assistant assistant;
  @Autowired private PublishedItems items;

  @Autowired
  @Qualifier("textPipeline")
  private IngestionPipeline pipeline;

  private static final class Recorder implements AnswerListener {
    List<Source> sources;
    final StringBuilder words = new StringBuilder();
    AnswerEnd end;

    @Override
    public void sources(List<Source> given) {
      sources = given;
    }

    @Override
    public void token(String text) {
      words.append(text);
    }

    @Override
    public void end(AnswerEnd given) {
      end = given;
    }
  }

  @BeforeEach
  void clearPrompts() {
    RecordingModel.PROMPTS.clear();
  }

  private ItemId indexed(String content) {
    ItemId item = items.published(content);
    pipeline.run(new IngestionContext(item, OptionalInt.empty()));
    return item;
  }

  private Recorder ask(SignedInUser asker, String question) {
    Recorder recorder = new Recorder();
    assistant.answer(assistant.prepare(asker, question), recorder);
    return recorder;
  }

  @Test
  void anotherDepartmentsPassageNeverReachesThePrompt() {
    items.freshDepartment();
    ItemId hidden = indexed("HIDDEN-7731 standby mail server password is in the safe.");
    items.freshDepartment();
    ItemId visible = indexed("Switch the MX record to the standby mail server.");

    Recorder recorder = ask(items.author(), "standby mail server");

    assertThat(recorder.sources)
        .isNotEmpty()
        .allSatisfy(source -> assertThat(source.itemId()).isEqualTo(visible.value()))
        .noneSatisfy(source -> assertThat(source.itemId()).isEqualTo(hidden.value()));
    assertThat(RecordingModel.PROMPTS)
        .singleElement()
        .satisfies(prompt -> {
          assertThat(prompt.user()).contains("Switch the MX record to the standby mail server.");
          assertThat(prompt.user()).doesNotContain("HIDDEN-7731");
        });
    assertThat(recorder.words).hasToString("Use the standby server [1].");
    assertThat(recorder.end.citations()).containsExactly(recorder.sources.get(0).id());
  }

  @Test
  void theSourcesCarryTheItemsRealTrustScore() {
    items.freshDepartment();
    indexed("Switch the MX record to the standby mail server.");

    Source source = ask(items.author(), "standby mail server").sources.get(0);

    assertThat(source.trust().factors()).hasSize(5);
    assertThat(source.trust().value()).isBetween(0.0, 1.0);
    assertThat(source.trust().badge())
        .as("published just now, so verification and freshness are full")
        .isIn(TrustBadge.HIGH, TrustBadge.MEDIUM);
  }
}
