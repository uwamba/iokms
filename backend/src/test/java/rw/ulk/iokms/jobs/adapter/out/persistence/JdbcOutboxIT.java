package rw.ulk.iokms.jobs.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

@IntegrationTest
class JdbcOutboxIT {

  @Autowired private JdbcOutbox outbox;
  @Autowired private TransactionTemplate tx;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void nothingUnsent() {
    jdbc.update("UPDATE outbox_event SET sent_at = now() WHERE sent_at IS NULL");
  }

  private static Job job(String version) {
    return Job.of(JobType.ITEM_PUBLISHED, UUID.randomUUID(), Map.of("version", version));
  }

  private List<Job> unsentNow() {
    return tx.execute(status -> outbox.claim(10));
  }

  private void added(Job... jobs) {
    tx.executeWithoutResult(status -> List.of(jobs).forEach(outbox::add));
  }

  @Test
  void aJobIsOnlyStoredInsideTheCallersTransaction() {
    Job job = job("1");

    assertThatThrownBy(() -> outbox.add(job)).isInstanceOf(IllegalTransactionStateException.class);
    assertThatThrownBy(() -> outbox.claim(1)).isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  void aStoredJobComesBackWholeUntilItIsMarkedSent() {
    Job first = job("1");
    Job second = job("2");
    added(first, second);

    List<Job> claimed = unsentNow();
    assertThat(claimed).containsExactly(first, second);

    tx.executeWithoutResult(status -> outbox.markSent(List.of(first.id())));
    assertThat(unsentNow()).containsExactly(second);
    tx.executeWithoutResult(status -> outbox.markSent(List.of()));
    assertThat(unsentNow()).containsExactly(second);
  }

  @Test
  void aRolledBackChangeLeavesNoJob() {
    Job job = job("1");

    tx.executeWithoutResult(status -> {
      outbox.add(job);
      status.setRollbackOnly();
    });

    assertThat(unsentNow()).isEmpty();
  }

  @Test
  void twoRelaysNeverClaimTheSameJob() throws Exception {
    Job first = job("1");
    Job second = job("2");
    added(first, second);
    CountDownLatch claimed = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);

    CompletableFuture<List<Job>> otherRelay =
        CompletableFuture.supplyAsync(() ->
            tx.execute(status -> {
              List<Job> jobs = outbox.claim(1);
              claimed.countDown();
              await(release);
              return jobs;
            }));
    assertThat(claimed.await(10, TimeUnit.SECONDS)).isTrue();
    List<Job> mine = unsentNow();
    release.countDown();

    assertThat(otherRelay.get(10, TimeUnit.SECONDS)).containsExactly(first);
    assertThat(mine).containsExactly(second);
  }

  private static void await(CountDownLatch latch) {
    try {
      assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
