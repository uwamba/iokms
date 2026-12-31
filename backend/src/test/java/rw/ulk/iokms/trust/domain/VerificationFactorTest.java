package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static rw.ulk.iokms.trust.domain.TrustFixtures.neverConfirmed;
import static rw.ulk.iokms.trust.domain.TrustFixtures.withReview;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

class VerificationFactorTest {

  private final VerificationFactor factor = new VerificationFactor();

  @ParameterizedTest(name = "{0}: {1}")
  @CsvSource({
    "PUBLISHED,      1.0, approved and current",
    "DUE_FOR_REVIEW, 0.5, 'approved, but due for review'",
    "DRAFT,          0.0, not currently approved",
    "IN_REVIEW,      0.0, not currently approved",
    "ARCHIVED,       0.0, not currently approved"
  })
  void scoresByLifecycleState(ItemStatus status, double expected, String explanation) {
    FactorResult result = factor.evaluate(withReview(neverConfirmed(status)));

    assertThat(result.kind()).isEqualTo(FactorKind.VERIFICATION);
    assertThat(result.score()).isEqualTo(expected);
    assertThat(result.explanation()).isEqualTo(explanation);
  }
}
