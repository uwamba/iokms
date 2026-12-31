package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.UserId;

class ReviewTest {

  private static final ItemId ITEM = ItemId.newId();
  private static final UserId BOB = new UserId("kc-bob");
  private static final Instant AT = Instant.parse("2026-12-30T08:00:00Z");

  @Test
  void theCommentIsTrimmedAndMayBeMissing() {
    assertThat(new Review(ITEM, 1, BOB, ReviewDecision.SENT_BACK, "  Fix it ", AT).comment())
        .isEqualTo("Fix it");
    assertThat(new Review(ITEM, 1, BOB, ReviewDecision.APPROVED, null, AT).comment()).isEmpty();
  }

  @Test
  void theVersionNumberStartsAtOne() {
    assertThat(new Review(ITEM, 1, BOB, ReviewDecision.APPROVED, "", AT).versionNumber())
        .isEqualTo(1);
    assertThatThrownBy(() -> new Review(ITEM, 0, BOB, ReviewDecision.APPROVED, "", AT))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("versionNumber must be at least 1: 0");
  }

  @Test
  void needsItemReviewerDecisionAndTime() {
    assertThatThrownBy(() -> new Review(null, 1, BOB, ReviewDecision.APPROVED, "", AT))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Review(ITEM, 1, null, ReviewDecision.APPROVED, "", AT))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Review(ITEM, 1, BOB, null, "", AT))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Review(ITEM, 1, BOB, ReviewDecision.APPROVED, "", null))
        .isInstanceOf(NullPointerException.class);
  }
}
