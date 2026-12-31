package rw.ulk.iokms.jobs.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

class JobWorkerTest {

  private static final Duration WAIT = Duration.ZERO;

  /** Records each job; fails the first {@code failures} runs. */
  private static final class RecordingHandler implements JobHandler {
    final List<Job> runs = new ArrayList<>();
    final List<String> told = new ArrayList<>();
    int failures;
    String refusal;
    boolean cannotRecord;

    @Override
    public JobType type() {
      return JobType.ITEM_PUBLISHED;
    }

    @Override
    public void handle(Job job) {
      runs.add(job);
      if (refusal != null) {
        throw new JobRefused(refusal);
      }
      if (failures > 0) {
        failures--;
        throw new IllegalStateException("index down");
      }
    }

    @Override
    public void failed(Job job, RuntimeException failure, boolean willRetry) {
      if (cannotRecord) {
        throw new IllegalStateException("status table down");
      }
      told.add(job.attempt() + ":" + failure.getMessage() + ":" + willRetry);
    }
  }

  private final FakeQueue queue = new FakeQueue();
  private final RecordingHandler handler = new RecordingHandler();
  private final JobWorker worker = new JobWorker(queue, List.of(handler));

  private Job queued() {
    Job job = Job.of(JobType.ITEM_PUBLISHED, UUID.randomUUID(), Map.of("version", "1"));
    queue.push(job);
    return job;
  }

  @Test
  void aJobIsRunByTheHandlerForItsTypeAndThenForgotten() {
    Job job = queued();

    assertThat(worker.runOnce(WAIT)).isTrue();

    assertThat(handler.runs).containsExactly(job);
    assertThat(queue.running).isEmpty();
    assertThat(queue.waiting).isEmpty();
  }

  @Test
  void anEmptyQueueMeansNoWork() {
    assertThat(worker.runOnce(WAIT)).isFalse();
    assertThat(handler.runs).isEmpty();
  }

  @Test
  void aFailedJobIsRetriedAfterADelay() {
    Job job = queued();
    handler.failures = 1;

    worker.runOnce(WAIT);

    assertThat(queue.running).isEmpty();
    assertThat(queue.waiting).isEmpty();
    assertThat(queue.delayed).containsExactly(Map.entry(job.nextAttempt(), Duration.ofSeconds(10)));
    queue.releaseDelayed();
    worker.runOnce(WAIT);
    assertThat(handler.runs).extracting(Job::attempt).containsExactly(1, 2);
    assertThat(queue.waiting).isEmpty();
    assertThat(queue.dead).isEmpty();
  }

  @Test
  void eachRetryWaitsThreeTimesLongerThanTheOneBefore() {
    assertThat(JobWorker.delayAfter(1)).isEqualTo(Duration.ofSeconds(10));
    assertThat(JobWorker.delayAfter(2)).isEqualTo(Duration.ofSeconds(30));
    assertThat(JobWorker.delayAfter(3)).isEqualTo(Duration.ofSeconds(90));
  }

  @Test
  void afterThreeFailedAttemptsTheJobIsDeadLetteredWithTheReason() {
    queued();
    handler.failures = 5;

    for (int round = 0; round < 5; round++) {
      queue.releaseDelayed();
      worker.runOnce(WAIT);
      assertThat(queue.running).isEmpty();
    }

    assertThat(handler.runs).extracting(Job::attempt).containsExactly(1, 2, 3);
    assertThat(queue.delayed.values()).isEmpty();
    assertThat(queue.dead.entrySet())
        .singleElement()
        .satisfies(entry -> {
          assertThat(entry.getKey().attempt()).isEqualTo(JobWorker.MAX_ATTEMPTS);
          assertThat(entry.getValue()).isEqualTo("java.lang.IllegalStateException: index down");
        });
  }

  @Test
  void aRefusedJobIsDeadLetteredAtOnceWithoutRetry() {
    Job job = queued();
    handler.refusal = "The document has 9 characters; the limit is 5";

    worker.runOnce(WAIT);

    assertThat(handler.runs).hasSize(1);
    assertThat(queue.delayed).isEmpty();
    assertThat(queue.dead)
        .containsExactly(Map.entry(job, "The document has 9 characters; the limit is 5"));
  }

  @Test
  void theHandlerIsToldOfEachFailureAndWhetherARetryFollows() {
    queued();
    handler.failures = 5;

    for (int round = 0; round < 3; round++) {
      queue.releaseDelayed();
      worker.runOnce(WAIT);
    }

    assertThat(handler.told)
        .containsExactly("1:index down:true", "2:index down:true", "3:index down:false");
  }

  @Test
  void theHandlerIsToldThatARefusedJobIsNotRetried() {
    queued();
    handler.refusal = "not a PDF";

    worker.runOnce(WAIT);

    assertThat(handler.told).containsExactly("1:not a PDF:false");
  }

  @Test
  void aHandlerThatCannotRecordAFailureDoesNotStopTheRetryOrTheDeadLetter() {
    Job job = queued();
    handler.failures = 1;
    handler.cannotRecord = true;

    worker.runOnce(WAIT);

    assertThat(queue.delayed).containsKey(job.nextAttempt());
    handler.refusal = "not a PDF";
    queue.releaseDelayed();
    worker.runOnce(WAIT);
    assertThat(queue.dead).containsEntry(job.nextAttempt(), "not a PDF");
    assertThat(queue.running).isEmpty();
  }

  @Test
  void aJobNobodyHandlesIsDeadLetteredAtOnce() {
    JobWorker withoutHandlers = new JobWorker(queue, List.of());
    Job job = queued();

    assertThat(withoutHandlers.runOnce(WAIT)).isTrue();

    assertThat(queue.dead).containsExactly(Map.entry(job, "no handler for ITEM_PUBLISHED"));
    assertThat(queue.running).isEmpty();
  }

  @Test
  void twoHandlersForOneTypeAreRefused() {
    List<JobHandler> twice = List.of(handler, new RecordingHandler());

    assertThatThrownBy(() -> new JobWorker(queue, twice))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("two handlers for ITEM_PUBLISHED");
  }
}
