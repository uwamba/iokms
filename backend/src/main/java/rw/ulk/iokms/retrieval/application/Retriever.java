package rw.ulk.iokms.retrieval.application;

import java.util.List;
import rw.ulk.iokms.retrieval.domain.Passage;

/**
 * Finds the passages for a question (spec D3 §2). Strategies and decorators share this one
 * interface, so they can be stacked, reordered or swapped in tests without changing callers.
 */
@FunctionalInterface
public interface Retriever {

  /** At most {@code query.limit()} passages, best first. */
  List<Passage> retrieve(RetrievalQuery query);
}
