package rw.ulk.iokms.assistant.application;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.assistant.domain.CitationCheck;
import rw.ulk.iokms.assistant.domain.PromptBuilder;
import rw.ulk.iokms.assistant.domain.PromptPassage;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.retrieval.application.RetrievalQuery;
import rw.ulk.iokms.retrieval.application.RetrievalSettings;
import rw.ulk.iokms.retrieval.application.Retriever;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.trust.application.TrustAssessor;
import rw.ulk.iokms.trust.domain.TrustScore;

/**
 * Answers a question from the passages the asker may read (spec D4 §1). It never searches or
 * prompts on its own: the retriever chain does the filtered search, and only its passages go into
 * the prompt. No passage means the model is not called.
 */
@Service
public class Assistant {

  static final String NOTHING_FOUND = "No passage you may read answers this question.";
  static final String NO_CITATION = "The answer cites no source; check it against the sources.";

  private final Retriever retriever;
  private final TrustAssessor trust;
  private final ChatModel model;
  private final RetrievalSettings retrieval;
  private final AssistantSettings settings;

  public Assistant(
      Retriever retriever,
      TrustAssessor trust,
      ChatModel model,
      RetrievalSettings retrieval,
      AssistantSettings settings) {
    this.retriever = retriever;
    this.trust = trust;
    this.model = model;
    this.retrieval = retrieval;
    this.settings = settings;
  }

  /**
   * Finds the passages and their trust, before anything is streamed.
   *
   * @throws InvalidFieldValues on {@code question} if it is blank or too long
   * @throws rw.ulk.iokms.shared.domain.ModelUnavailable if the question cannot be embedded
   */
  public PreparedAnswer prepare(SignedInUser asker, String question) {
    String text = question == null ? "" : question.strip();
    if (text.isEmpty()) {
      throw invalid("must not be blank");
    }
    if (text.length() > settings.maxQuestionChars()) {
      throw invalid("must be at most " + settings.maxQuestionChars() + " characters");
    }
    List<Passage> found = retriever.retrieve(RetrievalQuery.of(text, asker, retrieval.passages()));
    List<String> texts =
        PromptBuilder.fitting(
            found.stream().map(Passage::text).toList(), settings.passageBudgetChars());
    Map<ItemId, Optional<TrustScore>> scores = trustOf(found.subList(0, texts.size()));
    List<Source> sources = new ArrayList<>();
    List<PromptPassage> passages = new ArrayList<>();
    for (int i = 0; i < texts.size(); i++) {
      Passage passage = found.get(i);
      Optional<TrustScore> score = scores.get(passage.item());
      if (score.isPresent()) {
        int number = sources.size() + PromptPassage.FIRST;
        sources.add(source(passage, score.get()));
        passages.add(
            new PromptPassage(
                number,
                passage.itemTitle(),
                passage.versionNumber(),
                score.get().badge(),
                texts.get(i)));
      }
    }
    return new PreparedAnswer(text, sources, passages);
  }

  /**
   * Streams the answer: the sources first, then the model's words, then the checked citations.
   *
   * @throws rw.ulk.iokms.shared.domain.ModelUnavailable if the model fails while answering
   */
  public void answer(PreparedAnswer prepared, AnswerListener listener) {
    listener.sources(prepared.sources());
    if (prepared.sources().isEmpty()) {
      listener.end(new AnswerEnd(List.of(), 0, List.of(NOTHING_FOUND)));
      return;
    }
    StringBuilder answer = new StringBuilder();
    model.stream(
        PromptBuilder.build(prepared.question(), prepared.passages()),
        token -> {
          answer.append(token);
          listener.token(token);
        });
    listener.end(end(prepared, CitationCheck.check(answer.toString(), prepared.sources().size())));
  }

  private static AnswerEnd end(PreparedAnswer prepared, CitationCheck.Result checked) {
    List<String> warnings = new ArrayList<>();
    if (checked.cited().isEmpty()) {
      warnings.add(NO_CITATION);
    }
    for (int number : checked.cited()) {
      Source source = prepared.sources().get(number - 1);
      if (source.trust().badge().showsWarning()) {
        warnings.add(
            "Source ["
                + number
                + "] \""
                + source.itemTitle()
                + "\" has low trust; check it before relying on it.");
      }
    }
    return new AnswerEnd(
        checked.cited().stream().map(n -> prepared.sources().get(n - 1).id()).toList(),
        checked.removed(),
        warnings);
  }

  /** Each item's trust, worked out once even when several of its passages were found. */
  private Map<ItemId, Optional<TrustScore>> trustOf(List<Passage> passages) {
    return passages.stream()
        .map(Passage::item)
        .distinct()
        .collect(Collectors.toMap(item -> item, trust::assess, (a, b) -> a, LinkedHashMap::new));
  }

  private Source source(Passage passage, TrustScore score) {
    String text = passage.text();
    String excerpt =
        text.length() > settings.excerptChars()
            ? text.substring(0, settings.excerptChars()).strip() + "…"
            : text;
    return new Source(
        passage.chunkId(),
        passage.item().value(),
        passage.itemTitle(),
        passage.versionNumber(),
        excerpt,
        passage.score(),
        score);
  }

  private static InvalidFieldValues invalid(String reason) {
    return new InvalidFieldValues(List.of(new FieldError("question", reason)));
  }
}
