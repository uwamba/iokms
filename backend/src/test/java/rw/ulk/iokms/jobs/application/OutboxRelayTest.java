package rw.ulk.iokms.jobs.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

class OutboxRelayTest {

  /** Unsent rows; markSent removes them, as the sent_at filter does. */
  private static final class FakeUnsent implements UnsentJobs {
    final List<Job> rows = new ArrayList<>();
    final List<Integer> limits = new ArrayList<>();

    @Override
    public List<Job> claim(int limit) {
      limits.add(limit);
      return List.copyOf(rows.subList(0, Math.min(limit, rows.size())));
    }

    @Override
    public void markSent(List<UUID> jobIds) {
      rows.removeIf(job -> jobIds.contains(job.id()));
    }
  }

  private final FakeUnsent unsent = new FakeUnsent();
  private final FakeQueue queue = new FakeQueue();
  private final OutboxRelay relay = new OutboxRelay(unsent, queue);

  private static Job job() {
    return Job.of(JobType.ITEM_PUBLISHED, UUID.randomUUID(), Map.of());
  }

  @Test
  void unsentJobsArePushedInOrderAndMarkedSent() {
    Job first = job();
    Job second = job();
    unsent.rows.addAll(List.of(first, second));

    assertThat(relay.relayBatch()).isEqualTo(2);

    assertThat(queue.waiting).containsExactly(first, second);
    assertThat(unsent.rows).isEmpty();
  }

  @Test
  void aBatchIsAtMostFiftyJobs() {
    IntStream.range(0, OutboxRelay.BATCH_SIZE + 3).forEach(i -> unsent.rows.add(job()));

    assertThat(relay.relayBatch()).isEqualTo(50);
    assertThat(relay.relayBatch()).isEqualTo(3);
    assertThat(unsent.limits).containsOnly(50);
  }

  @Test
  void nothingUnsentMeansNothingPushed() {
    assertThat(relay.relayBatch()).isZero();
    assertThat(queue.waiting).isEmpty();
  }

  @Test
  void whenTheQueueIsDownTheJobsStayUnsent() {
    Job job = job();
    unsent.rows.add(job);
    queue.down = true;

    assertThatThrownBy(relay::relayBatch).hasMessage("queue is down");

    assertThat(unsent.rows).containsExactly(job);
  }
}
