package rw.ulk.iokms.retrieval.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import rw.ulk.iokms.knowledge.domain.ItemId;

class RetrievalDomainTest {

  private static final ItemId ITEM = new ItemId(UUID.randomUUID());

  private static Passage passage(String text, OptionalDouble trust) {
    return new Passage(UUID.randomUUID(), ITEM, "Core DB", 2, text, trust, 0, 0);
  }

  private static Passage passage(String text) {
    return passage(text, OptionalDouble.empty());
  }

  @Test
  void aPassageFirstInBothListsIsFullyRelevantAndFirstInOneIsAboutHalf() {
    Passage both = passage("both");
    Passage vectorOnly = passage("vector");
    Passage keywordOnly = passage("keyword");

    List<Passage> merged = RankFusion.merge(List.of(both, vectorOnly), List.of(both, keywordOnly));

    assertThat(merged).extracting(Passage::text).containsExactly("both", "vector", "keyword");
    assertThat(merged.get(0).relevance()).isEqualTo(1.0);
    // 1/62 over the best possible 2/61
    assertThat(merged.get(1).relevance()).isCloseTo(61.0 / 124, within(1e-12));
    assertThat(merged.get(2).relevance()).isEqualTo(merged.get(1).relevance());
    assertThat(merged.get(0).score()).isEqualTo(merged.get(0).relevance());
  }

  @Test
  void agreementBetweenTheListsBeatsOneListsTopHit() {
    Passage topVector = passage("top of vector only");
    Passage secondInBoth = passage("second in both");

    List<Passage> merged =
        RankFusion.merge(
            List.of(topVector, secondInBoth), List.of(passage("top keyword"), secondInBoth));

    assertThat(merged.get(0).text()).isEqualTo("second in both");
  }

  @Test
  void nothingFoundMergesToNothing() {
    assertThat(RankFusion.merge(List.of(), List.of())).isEmpty();
  }

  @Test
  void trustMultipliesRelevanceAndAnUnscoredItemCountsAsNeutral() {
    Passage stale = passage("stale", OptionalDouble.of(0.2)).withRelevance(1.0);
    Passage trusted = passage("trusted", OptionalDouble.of(0.9)).withRelevance(0.5);
    Passage unscored = passage("unscored").withRelevance(0.8);

    List<Passage> ranked = TrustRanking.rank(List.of(stale, trusted, unscored), 3);

    assertThat(ranked).extracting(Passage::text).containsExactly("trusted", "unscored", "stale");
    assertThat(ranked).extracting(Passage::score).containsExactly(0.45, 0.4, 0.2);
    assertThat(ranked.get(0).relevance()).isEqualTo(0.5);
  }

  @Test
  void rankingKeepsOnlyTheBestUpToTheLimit() {
    List<Passage> passages =
        List.of(
            passage("a").withRelevance(0.9),
            passage("b").withRelevance(0.8),
            passage("c").withRelevance(0.7));

    assertThat(TrustRanking.rank(passages, 2)).extracting(Passage::text).containsExactly("a", "b");
  }

  @ParameterizedTest
  @ValueSource(doubles = {-0.01, 1.01, Double.NaN})
  void relevanceAndScoreStayBetweenZeroAndOne(double value) {
    Passage passage = passage("x");

    assertThatThrownBy(() -> passage.withRelevance(value))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> passage.withScore(value)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void theBoundsThemselvesAreAllowed() {
    assertThat(passage("x").withRelevance(0.0).withScore(1.0).score()).isEqualTo(1.0);
    assertThat(passage("x").trustOrNeutral()).isEqualTo(Passage.NEUTRAL_TRUST);
  }
}
