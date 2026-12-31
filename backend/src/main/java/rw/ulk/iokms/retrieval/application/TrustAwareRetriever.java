package rw.ulk.iokms.retrieval.application;

import java.util.List;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.retrieval.domain.TrustRanking;

/**
 * Asks the next retriever for more candidates than needed, then keeps the best by relevance times
 * trust (spec D3 §2). It only reads the stored score, so ranking adds no cost (spec D7 §3).
 */
public final class TrustAwareRetriever implements Retriever {

  private final Retriever next;
  private final int candidates;

  public TrustAwareRetriever(Retriever next, int candidates) {
    this.next = next;
    this.candidates = candidates;
  }

  @Override
  public List<Passage> retrieve(RetrievalQuery query) {
    List<Passage> found = next.retrieve(query.withLimit(Math.max(candidates, query.limit())));
    return TrustRanking.rank(found, query.limit());
  }
}
