package rw.ulk.iokms.trust.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import rw.ulk.iokms.trust.application.TrustBackfill;

class TrustBackfillOnStartTest {

  @Test
  void startingQueuesTheItemsWithoutAScore() {
    TrustBackfill backfill = mock(TrustBackfill.class);
    when(backfill.queueMissing()).thenReturn(2);

    assertThat(new TrustBackfillOnStart(backfill).queueMissing()).isEqualTo(2);
  }
}
