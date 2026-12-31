package rw.ulk.iokms.retrieval.application;

import java.util.List;
import java.util.stream.Collectors;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.retrieval.domain.Passage;

/**
 * Writes each question and the items it found to the audit log (spec D4 §1: the query is audited).
 * The question is cut to {@link #MAX_QUESTION} characters.
 */
public final class AuditedRetriever implements Retriever {

  static final String ACTION = "QUESTION_ASKED";
  public static final int MAX_QUESTION = 200;

  private final Retriever next;
  private final AuditRecorder audit;

  public AuditedRetriever(Retriever next, AuditRecorder audit) {
    this.next = next;
    this.audit = audit;
  }

  @Override
  public List<Passage> retrieve(RetrievalQuery query) {
    List<Passage> found = next.retrieve(query);
    audit.record(query.asker().id(), ACTION, subject(query.text(), found));
    return found;
  }

  static String subject(String question, List<Passage> found) {
    String text = question.strip().replaceAll("\\s+", " ");
    String cut = text.length() > MAX_QUESTION ? text.substring(0, MAX_QUESTION) : text;
    String items =
        found.stream()
            .map(p -> p.item().value().toString())
            .distinct()
            .collect(Collectors.joining(","));
    return "question: " + cut + " | items: " + items;
  }
}
