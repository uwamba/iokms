package rw.ulk.iokms.retrieval.domain;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Merges the vector and keyword result lists (spec D5 §3) by Reciprocal Rank Fusion: a passage gets
 * {@code 1 / (K + rank)} from each list it is in. Ranks are used instead of raw scores, so the two
 * searches need no common scale. Relevance is that sum divided by its best possible value, so a
 * passage first in both lists has relevance 1 and one first in a single list has about 0.5.
 */
public final class RankFusion {

  /** The usual constant: it keeps one list's top hit from outweighing agreement between both. */
  public static final int K = 60;

  private static final double BEST = 2.0 / (K + 1);

  private RankFusion() {}

  /** Both lists best first; the result is best first, each passage once. */
  public static List<Passage> merge(List<Passage> byVector, List<Passage> byKeyword) {
    Map<UUID, Double> sums =
        Stream.concat(shares(byVector), shares(byKeyword))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, Double::sum));
    return Stream.concat(byVector.stream(), byKeyword.stream())
        .collect(
            Collectors.toMap(Passage::chunkId, p -> p, (first, again) -> first, LinkedHashMap::new))
        .values()
        .stream()
        .map(p -> p.withRelevance(Math.min(1.0, sums.get(p.chunkId()) / BEST)))
        // a stable sort: equal relevance keeps the vector hit before the keyword hit
        .sorted(Comparator.comparingDouble(Passage::relevance).reversed())
        .toList();
  }

  /** Each passage's share from one list: {@code 1 / (K + rank)}, ranks counted from 1. */
  private static Stream<Map.Entry<UUID, Double>> shares(List<Passage> ranked) {
    return IntStream.range(0, ranked.size())
        .mapToObj(i -> Map.entry(ranked.get(i).chunkId(), 1.0 / (K + i + 1)));
  }
}
