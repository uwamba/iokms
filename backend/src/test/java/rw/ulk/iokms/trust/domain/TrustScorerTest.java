package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static rw.ulk.iokms.trust.domain.TrustFixtures.COMPLETE;
import static rw.ulk.iokms.trust.domain.TrustFixtures.NO_FEEDBACK;
import static rw.ulk.iokms.trust.domain.TrustFixtures.TODAY;
import static rw.ulk.iokms.trust.domain.TrustFixtures.TRUSTED_SOURCE;
import static rw.ulk.iokms.trust.domain.TrustFixtures.confirmedDaysAgo;
import static rw.ulk.iokms.trust.domain.TrustFixtures.neverConfirmed;

import org.junit.jupiter.api.Test;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

class TrustScorerTest {

  private final TrustScorer defaultScorer = new TrustScorer(TrustWeights.defaults());

  /** Fresh, published, trusted owner, complete; feedback neutral (0.5). */
  private final TrustInputs freshItem =
      new TrustInputs(TODAY, confirmedDaysAgo(0), TRUSTED_SOURCE, NO_FEEDBACK, COMPLETE);

  @Test
  void freshPublishedItemScoresHighWithDefaultWeights() {
    // 0.30*1 + 0.25*1 + 0.15*1 + 0.15*0.5 + 0.15*1 = 0.925
    TrustScore score = defaultScorer.score(freshItem);

    assertThat(score.value()).isCloseTo(0.925, within(1e-9));
    assertThat(score.badge()).isEqualTo(TrustBadge.HIGH);
  }

  @Test
  void explainsEveryFactorInOrder() {
    assertThat(defaultScorer.score(freshItem).factors())
        .extracting(FactorResult::kind)
        .containsExactly(FactorKind.values());
  }

  @Test
  void aNeverPublishedDraftScoresLowAndShowsAWarning() {
    // 0.30*0 + 0.25*0 + 0.15*0.5 + 0.15*0.5 + 0.15*0 = 0.15
    TrustInputs draft =
        new TrustInputs(
            TODAY,
            neverConfirmed(ItemStatus.DRAFT),
            new TrustInputs.Source(false, false),
            NO_FEEDBACK,
            new TrustInputs.Completeness(0, 2));

    TrustScore score = defaultScorer.score(draft);

    assertThat(score.value()).isCloseTo(0.15, within(1e-9));
    assertThat(score.badge()).isEqualTo(TrustBadge.LOW);
    assertThat(score.badge().showsWarning()).isTrue();
  }

  @Test
  void aStaleItemDropsToMedium() {
    // 150 days old, cycle 100: freshness 0.5; others as fresh item -> 0.925 - 0.30*0.5 = 0.775
    // and due for review: verification 0.5 -> 0.775 - 0.25*0.5 = 0.65
    TrustInputs stale =
        new TrustInputs(
            TODAY,
            new TrustInputs.Review(
                ItemStatus.DUE_FOR_REVIEW,
                confirmedDaysAgo(150).lastConfirmedOn(),
                TrustFixtures.CYCLE),
            TRUSTED_SOURCE,
            NO_FEEDBACK,
            COMPLETE);

    TrustScore score = defaultScorer.score(stale);

    assertThat(score.value()).isCloseTo(0.65, within(1e-9));
    assertThat(score.badge()).isEqualTo(TrustBadge.MEDIUM);
  }

  @Test
  void weightsAreRelativeAndChangeTheScore() {
    // Only usage feedback counts: the score is exactly that factor (0.5)
    TrustScorer feedbackOnly = new TrustScorer(new TrustWeights(0, 0, 0, 1, 0));
    // Same proportions, ten times larger: same result as the defaults
    TrustScorer scaled = new TrustScorer(new TrustWeights(3.0, 2.5, 1.5, 1.5, 1.5));

    assertThat(feedbackOnly.score(freshItem).value()).isCloseTo(0.5, within(1e-9));
    assertThat(scaled.score(freshItem).value()).isCloseTo(0.925, within(1e-9));
  }

  @Test
  void aPerfectItemScoresExactlyOne() {
    TrustScorer withoutFeedback = new TrustScorer(new TrustWeights(1, 1, 1, 0, 1));

    assertThat(withoutFeedback.score(freshItem).value()).isEqualTo(1.0);
  }

  @Test
  void rejectsMissingWeightsOrInputs() {
    assertThatThrownBy(() -> new TrustScorer(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> defaultScorer.score(null)).isInstanceOf(NullPointerException.class);
  }
}
