package rw.ulk.iokms.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CitationCheckTest {

  @Test
  void citedNumbersAreKeptOnceInTheOrderFirstCited() {
    CitationCheck.Result result =
        CitationCheck.check("Switch the MX [2]. Then wait [1]. Check again [2].", 3);

    assertThat(result.cited()).containsExactly(2, 1);
    assertThat(result.removed()).isZero();
  }

  @Test
  void anInventedNumberIsRemovedAndCounted() {
    CitationCheck.Result result = CitationCheck.check("Done [1]. Also [7]. And [0].", 3);

    assertThat(result.cited()).containsExactly(1);
    assertThat(result.removed()).isEqualTo(2);
  }

  @Test
  void theLastPassageCountsAndTheOneAfterItDoesNot() {
    assertThat(CitationCheck.check("[3] [4]", 3).cited()).containsExactly(3);
    assertThat(CitationCheck.check("[3] [4]", 3).removed()).isEqualTo(1);
  }

  @Test
  void aMarkerMayCiteSeveralPassages() {
    CitationCheck.Result result = CitationCheck.check("Both say so [1, 3] and [2,9].", 3);

    assertThat(result.cited()).containsExactly(1, 3, 2);
    assertThat(result.removed()).isEqualTo(1);
  }

  @Test
  void textInBracketsIsNotACitation() {
    CitationCheck.Result result = CitationCheck.check("See [note] or [1a] or [] or [12345].", 3);

    assertThat(result.cited()).isEmpty();
    assertThat(result.removed()).isZero();
  }

  @Test
  void anAnswerWithoutMarkersCitesNothing() {
    CitationCheck.Result result = CitationCheck.check("I do not know.", 2);

    assertThat(result.cited()).isEmpty();
    assertThat(result.removed()).isZero();
  }
}
