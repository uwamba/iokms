package rw.ulk.iokms.assistant.application;

import java.util.List;
import java.util.UUID;

/**
 * The end of an answer (the contract's {@code done} event).
 *
 * @param citations the passages the answer really cites, after the answer check
 * @param removedCitations markers that pointed to no passage and must be hidden
 * @param warnings plain words, for example about a cited source of low trust
 */
public record AnswerEnd(List<UUID> citations, int removedCitations, List<String> warnings) {

  public AnswerEnd {
    citations = List.copyOf(citations);
    warnings = List.copyOf(warnings);
  }
}
