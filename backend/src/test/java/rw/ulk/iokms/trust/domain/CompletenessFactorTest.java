package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static rw.ulk.iokms.trust.domain.TrustFixtures.withCompleteness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CompletenessFactorTest {

  private final CompletenessFactor factor = new CompletenessFactor();

  @ParameterizedTest(name = "{0} of {1} filled: {2}")
  @CsvSource({"3, 3, 1.0", "2, 3, 0.6666666667", "1, 4, 0.25", "0, 2, 0.0"})
  void isTheShareOfRequiredFieldsFilled(int filled, int total, double expected) {
    FactorResult result =
        factor.evaluate(withCompleteness(new TrustInputs.Completeness(filled, total)));

    assertThat(result.kind()).isEqualTo(FactorKind.COMPLETENESS);
    assertThat(result.score()).isCloseTo(expected, within(1e-9));
    assertThat(result.explanation()).isEqualTo(filled + " of " + total + " required fields filled");
  }

  @Test
  void aTypeWithoutRequiredFieldsIsComplete() {
    FactorResult result = factor.evaluate(withCompleteness(new TrustInputs.Completeness(0, 0)));

    assertThat(result.score()).isEqualTo(1.0);
    assertThat(result.explanation()).isEqualTo("type has no required fields");
  }
}
