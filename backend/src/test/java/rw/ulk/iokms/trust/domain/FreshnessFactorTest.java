package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static rw.ulk.iokms.trust.domain.TrustFixtures.confirmedDaysAgo;
import static rw.ulk.iokms.trust.domain.TrustFixtures.neverConfirmed;
import static rw.ulk.iokms.trust.domain.TrustFixtures.withReview;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

class FreshnessFactorTest {

  private final FreshnessFactor factor = new FreshnessFactor();

  @ParameterizedTest(name = "confirmed {0} days ago, cycle 100: {1}")
  @CsvSource({
    "0,   1.00",
    "100, 1.00",
    "101, 0.99",
    "150, 0.50",
    "199, 0.01",
    "200, 0.00",
    "365, 0.00"
  })
  void fullWithinTheCycleThenFallsToZeroAtTwiceTheCycle(long daysAgo, double expected) {
    FactorResult result = factor.evaluate(withReview(confirmedDaysAgo(daysAgo)));

    assertThat(result.kind()).isEqualTo(FactorKind.FRESHNESS);
    assertThat(result.score()).isCloseTo(expected, within(1e-9));
    assertThat(result.explanation())
        .isEqualTo("confirmed " + daysAgo + " days ago; review cycle 100 days");
  }

  @Test
  void neverConfirmedScoresZero() {
    FactorResult result = factor.evaluate(withReview(neverConfirmed(ItemStatus.DRAFT)));

    assertThat(result.score()).isZero();
    assertThat(result.explanation()).isEqualTo("never published or confirmed");
  }
}
