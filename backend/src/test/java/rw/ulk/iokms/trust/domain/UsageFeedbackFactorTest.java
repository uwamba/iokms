package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static rw.ulk.iokms.trust.domain.TrustFixtures.withFeedback;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UsageFeedbackFactorTest {

  private final UsageFeedbackFactor factor = new UsageFeedbackFactor();

  private double score(int helpful, int unhelpful, int citations) {
    return factor
        .evaluate(withFeedback(new TrustInputs.Feedback(helpful, unhelpful, citations)))
        .score();
  }

  @ParameterizedTest(name = "helpful={0}, unhelpful={1}, citations={2}: {3}")
  @CsvSource({
    "0,  0,  0,  0.5",
    "1,  0,  0,  0.6666666667",
    "0,  1,  0,  0.3333333333",
    "8,  0,  0,  0.9",
    "0,  8,  0,  0.1",
    "3,  3,  0,  0.5",
    "0,  0,  10, 0.6666666667",
    "0,  1,  10, 0.5"
  })
  void smoothsVotesAndCountsTenCitationsAsOneHelpfulVote(
      int helpful, int unhelpful, int citations, double expected) {
    assertThat(score(helpful, unhelpful, citations)).isCloseTo(expected, within(1e-9));
  }

  @Test
  void aSingleCitationCountsAsATenthOfAVote() {
    assertThat(score(0, 0, 1)).isCloseTo(1.1 / 2.1, within(1e-9));
  }

  @Test
  void explainsTheCounts() {
    FactorResult result = factor.evaluate(withFeedback(new TrustInputs.Feedback(3, 1, 20)));

    assertThat(result.kind()).isEqualTo(FactorKind.USAGE_FEEDBACK);
    assertThat(result.explanation()).isEqualTo("3 helpful, 1 unhelpful votes; cited 20 times");
  }
}
