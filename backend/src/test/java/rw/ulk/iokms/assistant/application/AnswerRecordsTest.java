package rw.ulk.iokms.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.assistant.domain.PromptPassage;
import rw.ulk.iokms.trust.domain.TrustBadge;
import rw.ulk.iokms.trust.domain.TrustScore;

class AnswerRecordsTest {

  private static final Source SOURCE =
      new Source(
          UUID.randomUUID(),
          UUID.randomUUID(),
          "Mail",
          1,
          "Switch.",
          0.5,
          new TrustScore(0.9, TrustBadge.HIGH, List.of()));
  private static final PromptPassage PASSAGE =
      new PromptPassage(PromptPassage.FIRST, "Mail", 1, TrustBadge.HIGH, "Switch.");

  @Test
  void everySourceNeedsItsPromptPassage() {
    assertThat(new PreparedAnswer("How?", List.of(SOURCE), List.of(PASSAGE)).sources())
        .containsExactly(SOURCE);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new PreparedAnswer("How?", List.of(SOURCE), List.of()))
        .withMessage("every source needs its prompt passage");
  }

  @Test
  void passagesAreNumberedFromOne() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new PromptPassage(0, "Mail", 1, TrustBadge.HIGH, "Switch."))
        .withMessage("number must be 1 or more: 0");
  }

  @Test
  void everyAssistantLimitMustBePositive() {
    assertThat(new AssistantSettings(1, 1, 1).excerptChars()).isEqualTo(1);
    for (int[] limits : new int[][] {{0, 1, 1}, {1, 0, 1}, {1, 1, 0}}) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new AssistantSettings(limits[0], limits[1], limits[2]))
          .withMessage("assistant limits must be positive");
    }
  }
}
