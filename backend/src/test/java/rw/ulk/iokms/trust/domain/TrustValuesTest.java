package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/** Construction rules of the trust value types: inputs, results, weights, badge, score. */
class TrustValuesTest {

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void reviewCycleMustBePositive(int days) {
    assertThatThrownBy(() -> new TrustInputs.Review(ItemStatus.DRAFT, Optional.empty(), days))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("reviewCycleDays must be positive: " + days);
  }

  @Test
  void reviewRejectsMissingParts() {
    assertThatThrownBy(() -> new TrustInputs.Review(null, Optional.empty(), 1))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new TrustInputs.Review(ItemStatus.DRAFT, null, 1))
        .isInstanceOf(NullPointerException.class);
  }

  @ParameterizedTest
  @CsvSource({"-1, 0, 0", "0, -1, 0", "0, 0, -1"})
  void feedbackCountsMustNotBeNegative(int helpful, int unhelpful, int citations) {
    assertThatThrownBy(() -> new TrustInputs.Feedback(helpful, unhelpful, citations))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("feedback counts must not be negative");
  }

  @ParameterizedTest
  @CsvSource({"-1, 2", "3, 2"})
  void filledMustBeBetweenZeroAndTotal(int filled, int total) {
    assertThatThrownBy(() -> new TrustInputs.Completeness(filled, total))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void inputsRejectMissingParts() {
    LocalDate today = TrustFixtures.TODAY;
    TrustInputs.Review review = TrustFixtures.confirmedDaysAgo(0);
    TrustInputs.Source source = TrustFixtures.TRUSTED_SOURCE;
    TrustInputs.Feedback feedback = TrustFixtures.NO_FEEDBACK;
    TrustInputs.Completeness complete = TrustFixtures.COMPLETE;

    assertThatThrownBy(() -> new TrustInputs(null, review, source, feedback, complete))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new TrustInputs(today, null, source, feedback, complete))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new TrustInputs(today, review, null, feedback, complete))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new TrustInputs(today, review, source, null, complete))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new TrustInputs(today, review, source, feedback, null))
        .isInstanceOf(NullPointerException.class);
  }

  @ParameterizedTest
  @ValueSource(doubles = {-0.01, 1.01, Double.NaN})
  void factorScoreMustBeBetweenZeroAndOne(double score) {
    assertThatThrownBy(() -> new FactorResult(FactorKind.FRESHNESS, score, "x"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("score must be between 0 and 1");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = " ")
  void factorExplanationMustNotBeBlank(String explanation) {
    assertThatThrownBy(() -> new FactorResult(FactorKind.FRESHNESS, 0.5, explanation))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("explanation must not be blank");
  }

  @Test
  void factorResultAcceptsTheLimitsAndNeedsAKind() {
    assertThat(new FactorResult(FactorKind.FRESHNESS, 0.0, "x").score()).isZero();
    assertThat(new FactorResult(FactorKind.FRESHNESS, 1.0, "x").score()).isEqualTo(1.0);
    assertThatThrownBy(() -> new FactorResult(null, 0.5, "x"))
        .isInstanceOf(NullPointerException.class);
  }

  @ParameterizedTest
  @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY})
  void weightsMustBeFiniteAndNotNegative(double bad) {
    assertThatThrownBy(() -> new TrustWeights(bad, 1, 1, 1, 1))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("freshness weight must be 0 or more");
    assertThatThrownBy(() -> new TrustWeights(1, bad, 1, 1, 1))
        .hasMessageStartingWith("verification weight");
    assertThatThrownBy(() -> new TrustWeights(1, 1, bad, 1, 1))
        .hasMessageStartingWith("sourceAuthority weight");
    assertThatThrownBy(() -> new TrustWeights(1, 1, 1, bad, 1))
        .hasMessageStartingWith("usageFeedback weight");
    assertThatThrownBy(() -> new TrustWeights(1, 1, 1, 1, bad))
        .hasMessageStartingWith("completeness weight");
  }

  @Test
  void atLeastOneWeightMustBeAboveZero() {
    assertThatThrownBy(() -> new TrustWeights(0, 0, 0, 0, 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("at least one weight must be above 0");
    assertThat(new TrustWeights(0, 0, 0, 0, 0.1).total()).isEqualTo(0.1);
  }

  @ParameterizedTest(name = "only weight {0} set")
  @ValueSource(ints = {0, 1, 2, 3, 4})
  void anySingleWeightAboveZeroIsEnough(int position) {
    double[] w = new double[5];
    w[position] = 0.5;

    TrustWeights weights = new TrustWeights(w[0], w[1], w[2], w[3], w[4]);

    assertThat(weights.total()).isEqualTo(0.5);
    assertThat(weights.of(FactorKind.values()[position])).isEqualTo(0.5);
  }

  @Test
  void defaultWeightsFavourFreshnessAndVerification() {
    TrustWeights weights = TrustWeights.defaults();

    assertThat(weights.of(FactorKind.FRESHNESS)).isEqualTo(0.30);
    assertThat(weights.of(FactorKind.VERIFICATION)).isEqualTo(0.25);
    assertThat(weights.of(FactorKind.SOURCE_AUTHORITY)).isEqualTo(0.15);
    assertThat(weights.of(FactorKind.USAGE_FEEDBACK)).isEqualTo(0.15);
    assertThat(weights.of(FactorKind.COMPLETENESS)).isEqualTo(0.15);
    assertThat(weights.total()).isCloseTo(1.0, org.assertj.core.api.Assertions.within(1e-12));
  }

  @ParameterizedTest(name = "{0}: {1}")
  @CsvSource({
    "1.0,    HIGH",
    "0.75,   HIGH",
    "0.7499, MEDIUM",
    "0.5,    MEDIUM",
    "0.4999, LOW",
    "0.0,    LOW"
  })
  void badgeThresholds(double score, TrustBadge expected) {
    assertThat(TrustBadge.of(score)).isEqualTo(expected);
  }

  @Test
  void onlyALowBadgeShowsAWarning() {
    assertThat(TrustBadge.LOW.showsWarning()).isTrue();
    assertThat(TrustBadge.MEDIUM.showsWarning()).isFalse();
    assertThat(TrustBadge.HIGH.showsWarning()).isFalse();
  }

  @ParameterizedTest
  @ValueSource(doubles = {-0.01, 1.01, Double.NaN})
  void scoreValueMustBeBetweenZeroAndOne(double value) {
    assertThatThrownBy(() -> new TrustScore(value, TrustBadge.LOW, List.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("value must be between 0 and 1");
  }

  @Test
  void scoreValueAcceptsTheLimits() {
    assertThat(new TrustScore(0.0, TrustBadge.LOW, List.of()).value()).isZero();
    assertThat(new TrustScore(1.0, TrustBadge.HIGH, List.of()).value()).isEqualTo(1.0);
  }

  @Test
  void scoreKeepsAnUnmodifiableCopyOfItsFactors() {
    List<FactorResult> factors = new ArrayList<>();
    factors.add(new FactorResult(FactorKind.FRESHNESS, 1.0, "fresh"));

    TrustScore score = new TrustScore(1.0, TrustBadge.HIGH, factors);
    factors.clear();

    assertThat(score.factors()).hasSize(1);
    assertThatThrownBy(() -> score.factors().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> new TrustScore(1.0, null, List.of()))
        .isInstanceOf(NullPointerException.class);
  }
}
