package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.ErrorKind;

/** The knowledge module's errors are conflicts (HTTP 409) with stable codes for clients. */
class KnowledgeErrorsTest {

  @Test
  void aRefusedMoveIsAConflict() {
    IllegalTransition refused = new IllegalTransition(ItemStatus.DRAFT, LifecycleAction.APPROVE);

    assertThat(refused.kind()).isEqualTo(ErrorKind.CONFLICT);
    assertThat(refused.code()).isEqualTo("ILLEGAL_TRANSITION");
  }

  @Test
  void aStaleSaveIsAConflict() {
    StaleItemException stale = new StaleItemException(ItemId.newId(), 3);

    assertThat(stale.kind()).isEqualTo(ErrorKind.CONFLICT);
    assertThat(stale.code()).isEqualTo("STALE_REVISION");
  }
}
