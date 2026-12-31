package rw.ulk.iokms.assistant.application;

import java.util.List;
import java.util.Objects;
import rw.ulk.iokms.assistant.domain.PromptPassage;

/**
 * A question whose passages are found and checked, ready to be answered. Preparing happens before
 * the stream starts, so its errors are normal JSON responses (contract: errors before the stream).
 *
 * @param sources the source list, in prompt order
 * @param passages the same passages as the model will see them
 */
public record PreparedAnswer(String question, List<Source> sources, List<PromptPassage> passages) {

  public PreparedAnswer {
    Objects.requireNonNull(question, "question");
    sources = List.copyOf(sources);
    passages = List.copyOf(passages);
    if (sources.size() != passages.size()) {
      throw new IllegalArgumentException("every source needs its prompt passage");
    }
  }
}
