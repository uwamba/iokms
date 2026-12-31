package rw.ulk.iokms.ingestion.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import rw.ulk.iokms.ingestion.application.IndexBackfill;

class BackfillOnStartTest {

  @Test
  void startingQueuesTheMissingItems() {
    IndexBackfill backfill = mock(IndexBackfill.class);
    when(backfill.queueMissing()).thenReturn(3);

    assertThat(new BackfillOnStart(backfill).queueMissing()).isEqualTo(3);
  }
}
