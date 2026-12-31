package rw.ulk.iokms.jobs.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.application.JobQueue;
import rw.ulk.iokms.jobs.application.JobWorker;
import rw.ulk.iokms.jobs.application.OutboxRelay;

class WorkerLoopTest {

  private final OutboxRelay relay = mock(OutboxRelay.class);
  private final JobWorker worker = mock(JobWorker.class);
  private final JobQueue queue = mock(JobQueue.class);
  private final WorkerLoop loop = new WorkerLoop(relay, worker, queue);

  @Test
  void startingPutsBackTheJobsLeftRunning() {
    when(queue.recoverUnfinished()).thenReturn(2, 0);

    assertThat(loop.recover()).isEqualTo(2);
    assertThat(loop.recover()).isZero();
  }

  @Test
  void theRelayRunsUntilNothingIsLeftToSend() {
    when(relay.relayBatch()).thenReturn(50, 3, 0);

    loop.relay();

    verify(relay, times(3)).relayBatch();
  }

  @Test
  void aRelayFailureWaitsForTheNextRound() {
    when(relay.relayBatch()).thenThrow(new IllegalStateException("redis down"));

    assertThatCode(loop::relay).doesNotThrowAnyException();
  }

  @Test
  void theWorkerRunsUntilTheQueueIsEmpty() {
    when(worker.runOnce(WorkerLoop.WAIT)).thenReturn(true, true, false);

    loop.work();

    verify(worker, times(3)).runOnce(WorkerLoop.WAIT);
  }

  @Test
  void aQueueFailureWaitsForTheNextRound() {
    when(worker.runOnce(WorkerLoop.WAIT)).thenThrow(new IllegalStateException("redis down"));

    assertThatCode(loop::work).doesNotThrowAnyException();
  }
}
