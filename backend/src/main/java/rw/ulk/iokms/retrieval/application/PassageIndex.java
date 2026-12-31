package rw.ulk.iokms.retrieval.application;

import java.util.List;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.retrieval.domain.Passage;

/**
 * The two searches on the chunk table (spec D5 §3; the spec's VectorIndexPort). Both take the
 * viewer, and the access filter is part of the same query as the search, so a chunk the viewer may
 * not see is never even compared.
 */
public interface PassageIndex {

  /** The chunks nearest to the question's vector, nearest first. */
  List<Passage> nearest(Vector question, Viewer viewer, int limit);

  /** The chunks matching the question's words, best first. */
  List<Passage> matching(String question, Viewer viewer, int limit);
}
