package rw.ulk.iokms.jobs.domain;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One unit of background work about one subject, such as an item.
 *
 * <p>The id stays the same across retries, so a handler can tell a repeat from new work: a job can
 * run more than once (spec D5 §2), and every handler must be safe to repeat.
 *
 * @param id stable identity of the job
 * @param type what to do
 * @param subjectId what to do it to
 * @param payload extra values for the handler, as text
 * @param attempt 1 for the first run, then one more per retry
 */
public record Job(UUID id, JobType type, UUID subjectId, Map<String, String> payload, int attempt) {

  public static final int FIRST_ATTEMPT = 1;

  public Job {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(subjectId, "subjectId");
    payload = Map.copyOf(Objects.requireNonNull(payload, "payload"));
    if (attempt < FIRST_ATTEMPT) {
      throw new IllegalArgumentException("attempt must be at least 1: " + attempt);
    }
  }

  /** A new job, on its first attempt. */
  public static Job of(JobType type, UUID subjectId, Map<String, String> payload) {
    return new Job(UUID.randomUUID(), type, subjectId, payload, FIRST_ATTEMPT);
  }

  /** The same job, for its next attempt after a failure. */
  public Job nextAttempt() {
    return new Job(id, type, subjectId, payload, attempt + 1);
  }
}
