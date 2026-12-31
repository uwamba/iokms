package rw.ulk.iokms.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.assistant.domain.Prompt;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.retrieval.application.RetrievalQuery;
import rw.ulk.iokms.retrieval.application.RetrievalSettings;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.shared.domain.ModelUnavailable;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.trust.application.TrustAssessor;
import rw.ulk.iokms.trust.application.TrustFacts;
import rw.ulk.iokms.trust.application.TrustSettings;
import rw.ulk.iokms.trust.domain.TrustBadge;

class AssistantTest {

  private static final Clock TODAY =
      Clock.fixed(Instant.parse("2026-12-30T10:00:00Z"), ZoneOffset.UTC);
  private static final SignedInUser ALICE =
      new SignedInUser(new UserId("alice-id"), "alice", "Alice", Set.of("reader"), Set.of());

  /** Published yesterday by an approver of the department: a high score. */
  private static final TrustFacts TRUSTED =
      new TrustFacts(
          ItemStatus.PUBLISHED,
          90,
          Optional.of(Instant.parse("2026-12-29T10:00:00Z")),
          true,
          true,
          3,
          3);

  /** Never confirmed, owner from elsewhere, fields missing: a low score. */
  private static final TrustFacts DOUBTFUL =
      new TrustFacts(ItemStatus.DRAFT, 90, Optional.empty(), false, false, 0, 2);

  private final Map<ItemId, TrustFacts> facts = new HashMap<>();
  private final List<Passage> found = new ArrayList<>();
  private final List<RetrievalQuery> queries = new ArrayList<>();
  private final List<Prompt> prompts = new ArrayList<>();
  private List<String> reply = List.of("Switch the MX record [1].");
  private int assessed;

  private final TrustAssessor trust =
      new TrustAssessor(
          item -> {
            assessed++;
            return Optional.ofNullable(facts.get(item));
          },
          TODAY,
          new TrustSettings(0.30, 0.25, 0.15, 0.15, 0.15));

  private Assistant assistant(AssistantSettings settings) {
    return new Assistant(
        query -> {
          queries.add(query);
          return found;
        },
        trust,
        (prompt, tokens) -> {
          prompts.add(prompt);
          reply.forEach(tokens);
        },
        new RetrievalSettings(20, 6),
        settings);
  }

  private final Assistant assistant = assistant(new AssistantSettings(1000, 6000, 300));

  private ItemId item(TrustFacts itemFacts) {
    ItemId item = new ItemId(UUID.randomUUID());
    facts.put(item, itemFacts);
    return item;
  }

  private Passage passage(ItemId item, String title, String text) {
    Passage passage =
        new Passage(UUID.randomUUID(), item, title, 2, text, OptionalDouble.empty(), 0.9, 0.8);
    found.add(passage);
    return passage;
  }

  /** Records what reaches the browser, in order. */
  private static final class Recorder implements AnswerListener {
    final List<String> events = new ArrayList<>();
    List<Source> sources;
    AnswerEnd end;

    @Override
    public void sources(List<Source> given) {
      events.add("sources");
      sources = given;
    }

    @Override
    public void token(String text) {
      events.add("token:" + text);
    }

    @Override
    public void end(AnswerEnd given) {
      events.add("done");
      end = given;
    }
  }

  private Recorder ask(String question) {
    Recorder recorder = new Recorder();
    assistant.answer(assistant.prepare(ALICE, question), recorder);
    return recorder;
  }

  @Test
  void theSourcesComeFirstThenTheWordsThenTheCheckedCitations() {
    Passage mail = passage(item(TRUSTED), "Mail server failover", "Switch the MX record.");
    reply = List.of("Switch ", "the MX ", "record [1].");

    Recorder recorder = ask("  How do we fail over mail?  ");

    assertThat(recorder.events)
        .containsExactly("sources", "token:Switch ", "token:the MX ", "token:record [1].", "done");
    assertThat(recorder.sources)
        .singleElement()
        .satisfies(source -> {
          assertThat(source.id()).isEqualTo(mail.chunkId());
          assertThat(source.itemId()).isEqualTo(mail.item().value());
          assertThat(source.itemTitle()).isEqualTo("Mail server failover");
          assertThat(source.versionNumber()).isEqualTo(2);
          assertThat(source.excerpt()).isEqualTo("Switch the MX record.");
          assertThat(source.score()).isEqualTo(0.8);
          assertThat(source.trust().badge()).isEqualTo(TrustBadge.HIGH);
        });
    assertThat(recorder.end).isEqualTo(new AnswerEnd(List.of(mail.chunkId()), 0, List.of()));
    assertThat(queries)
        .singleElement()
        .satisfies(query -> {
          assertThat(query.text()).isEqualTo("How do we fail over mail?");
          assertThat(query.asker()).isEqualTo(ALICE);
          assertThat(query.limit()).isEqualTo(6);
        });
    assertThat(prompts.get(0).user())
        .contains("item=\"Mail server failover\" version=\"2\" trust=\"HIGH\"")
        .contains("Switch the MX record.")
        .contains("<question>\nHow do we fail over mail?\n</question>");
  }

  @Test
  void whenNothingIsFoundTheModelIsNeverCalled() {
    Recorder recorder = ask("What is the canteen menu?");

    assertThat(recorder.events).containsExactly("sources", "done");
    assertThat(recorder.sources).isEmpty();
    assertThat(recorder.end)
        .isEqualTo(new AnswerEnd(List.of(), 0, List.of(Assistant.NOTHING_FOUND)));
    assertThat(prompts).isEmpty();
  }

  @Test
  void anInventedCitationIsRemovedAndCounted() {
    Passage mail = passage(item(TRUSTED), "Mail", "Switch the MX record.");
    reply = List.of("Switch it [1]. Call the vendor [7].");

    AnswerEnd end = ask("How?").end;

    assertThat(end.citations()).containsExactly(mail.chunkId());
    assertThat(end.removedCitations()).isEqualTo(1);
    assertThat(end.warnings()).isEmpty();
  }

  @Test
  void anAnswerCitingNothingIsFlagged() {
    passage(item(TRUSTED), "Mail", "Switch the MX record.");
    reply = List.of("Probably reboot it.");

    AnswerEnd end = ask("How?").end;

    assertThat(end.citations()).isEmpty();
    assertThat(end.warnings()).containsExactly(Assistant.NO_CITATION);
  }

  @Test
  void citingALowTrustSourceWarnsAndCitingOnlyTrustedOnesDoesNot() {
    Passage trusted = passage(item(TRUSTED), "Mail server failover", "Switch the MX record.");
    Passage doubtful = passage(item(DOUBTFUL), "Old notes", "Reboot everything.");
    reply = List.of("Reboot [2], then switch [1].");

    AnswerEnd end = ask("How?").end;

    assertThat(end.citations()).containsExactly(doubtful.chunkId(), trusted.chunkId());
    assertThat(end.warnings())
        .containsExactly("Source [2] \"Old notes\" has low trust; check it before relying on it.");
  }

  @Test
  void aPassageWhoseItemIsGoneIsSkippedAndTheNumbersStayConsecutive() {
    passage(new ItemId(UUID.randomUUID()), "Deleted meanwhile", "Gone.");
    Passage kept = passage(item(TRUSTED), "Mail", "Switch the MX record.");

    Recorder recorder = ask("How?");

    assertThat(recorder.sources).extracting(Source::id).containsExactly(kept.chunkId());
    assertThat(prompts.get(0).user())
        .contains("<passage number=\"1\" item=\"Mail\"")
        .doesNotContain("Gone.")
        .doesNotContain("number=\"2\"");
  }

  @Test
  void eachItemIsAssessedOnceEvenWithSeveralPassages() {
    ItemId mail = item(TRUSTED);
    passage(mail, "Mail", "Part one.");
    passage(mail, "Mail", "Part two.");

    assertThat(ask("How?").sources).hasSize(2);
    assertThat(assessed).isEqualTo(1);
  }

  @Test
  void passagesBeyondTheBudgetAreLeftOutAndALongExcerptIsCut() {
    Assistant small = assistant(new AssistantSettings(1000, 25, 10));
    passage(item(TRUSTED), "Mail", "Switch the MX record now.");
    passage(item(TRUSTED), "More", "Does not fit.");

    Recorder recorder = new Recorder();
    small.answer(small.prepare(ALICE, "How?"), recorder);

    assertThat(recorder.sources)
        .singleElement()
        .satisfies(source -> assertThat(source.excerpt()).isEqualTo("Switch the…"));
    assertThat(prompts.get(0).user())
        .contains("Switch the MX record now.")
        .doesNotContain("Does not fit.");
  }

  @Test
  void anExcerptExactlyAtTheLimitIsNotCut() {
    Assistant small = assistant(new AssistantSettings(1000, 6000, 10));
    passage(item(TRUSTED), "Mail", "0123456789");

    Recorder recorder = new Recorder();
    small.answer(small.prepare(ALICE, "How?"), recorder);

    assertThat(recorder.sources.get(0).excerpt()).isEqualTo("0123456789");
  }

  @Test
  void aBlankOrMissingQuestionIsRefusedOnTheQuestionField() {
    for (String question : new String[] {null, "", "   \n "}) {
      assertThatThrownBy(() -> assistant.prepare(ALICE, question))
          .isInstanceOfSatisfying(
              InvalidFieldValues.class,
              e ->
                  assertThat(e.errors())
                      .containsExactly(new FieldError("question", "must not be blank")));
    }
    assertThat(queries).isEmpty();
  }

  @Test
  void aQuestionIsAtMostTheLimitAfterTrimming() {
    Assistant small = assistant(new AssistantSettings(5, 6000, 300));

    assertThat(small.prepare(ALICE, "  12345  ").question()).isEqualTo("12345");
    assertThatThrownBy(() -> small.prepare(ALICE, "123456"))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(new FieldError("question", "must be at most 5 characters")));
  }

  @Test
  void aModelFailureWhileAnsweringReachesTheCallerAfterTheSources() {
    passage(item(TRUSTED), "Mail", "Switch the MX record.");
    Assistant broken =
        new Assistant(
            query -> found,
            trust,
            (prompt, tokens) -> {
              tokens.accept("Switch ");
              throw new ModelUnavailable(new IllegalStateException("model crashed"));
            },
            new RetrievalSettings(20, 6),
            new AssistantSettings(1000, 6000, 300));
    Recorder recorder = new Recorder();
    PreparedAnswer prepared = broken.prepare(ALICE, "How?");

    assertThatThrownBy(() -> broken.answer(prepared, recorder))
        .isInstanceOf(ModelUnavailable.class);
    assertThat(recorder.events).containsExactly("sources", "token:Switch ");
  }
}
