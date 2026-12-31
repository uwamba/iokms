package rw.ulk.iokms.retrieval.domain;

import java.util.Comparator;
import java.util.List;

/**
 * Orders passages by relevance times trust (spec D3 §2, TrustAwareRetriever), so a well-matching
 * but stale or unverified source falls below a slightly weaker trusted one.
 */
public final class TrustRanking {

  private TrustRanking() {}

  /** The best {@code limit} passages, best first; equal scores keep their relevance order. */
  public static List<Passage> rank(List<Passage> passages, int limit) {
    return passages.stream()
        .map(p -> p.withScore(p.relevance() * p.trustOrNeutral()))
        .sorted(Comparator.comparingDouble(Passage::score).reversed())
        .limit(limit)
        .toList();
  }
}
