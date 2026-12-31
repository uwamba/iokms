package rw.ulk.iokms.jobs.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JobTest {

  private static final UUID SUBJECT = UUID.fromString("00000000-0000-4000-8000-000000000001");

  @Test
  void aNewJobIsOnItsFirstAttemptWithItsOwnId() {
    Job first = Job.of(JobType.ITEM_PUBLISHED, SUBJECT, Map.of("version", "1"));
    Job second = Job.of(JobType.ITEM_PUBLISHED, SUBJECT, Map.of("version", "1"));

    assertThat(first.attempt()).isEqualTo(1);
    assertThat(first.type()).isEqualTo(JobType.ITEM_PUBLISHED);
    assertThat(first.subjectId()).isEqualTo(SUBJECT);
    assertThat(first.payload()).containsExactly(Map.entry("version", "1"));
    assertThat(first.id()).isNotEqualTo(second.id());
  }

  @Test
  void theNextAttemptIsTheSameJobCountedOnce() {
    Job job = Job.of(JobType.ITEM_PUBLISHED, SUBJECT, Map.of("version", "1"));

    Job retry = job.nextAttempt().nextAttempt();

    assertThat(retry.attempt()).isEqualTo(3);
    assertThat(retry).usingRecursiveComparison().ignoringFields("attempt").isEqualTo(job);
  }

  @Test
  void thePayloadCannotBeChangedFromOutside() {
    Map<String, String> payload = new HashMap<>(Map.of("version", "1"));
    Job job = Job.of(JobType.ITEM_PUBLISHED, SUBJECT, payload);

    payload.put("version", "2");

    assertThat(job.payload()).containsEntry("version", "1");
    assertThatThrownBy(() -> job.payload().put("x", "y"))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void anAttemptStartsAtOne(int attempt) {
    UUID id = UUID.randomUUID();

    assertThatThrownBy(() -> new Job(id, JobType.ITEM_PUBLISHED, SUBJECT, Map.of(), attempt))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("attempt must be at least 1: " + attempt);
  }

  @Test
  void everyPartIsRequired() {
    UUID id = UUID.randomUUID();
    JobType type = JobType.ITEM_PUBLISHED;
    Map<String, String> none = Map.of();

    assertThatThrownBy(() -> new Job(null, type, SUBJECT, none, 1)).hasMessage("id");
    assertThatThrownBy(() -> new Job(id, null, SUBJECT, none, 1)).hasMessage("type");
    assertThatThrownBy(() -> new Job(id, type, null, none, 1)).hasMessage("subjectId");
    assertThatThrownBy(() -> new Job(id, type, SUBJECT, null, 1)).hasMessage("payload");
  }
}
