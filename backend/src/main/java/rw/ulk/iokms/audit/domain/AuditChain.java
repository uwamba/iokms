package rw.ulk.iokms.audit.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/** Builds the next audit event, linked to the last one by its hash (spec D5 §5). Stateless. */
public final class AuditChain {

  /**
   * Returns the event that follows {@code last}.
   *
   * <p>The time is cut to microseconds before hashing, because PostgreSQL stores no finer: a hash
   * over nanoseconds would no longer match once the event is read back.
   *
   * @param last the newest event in the log; empty when the log is empty
   */
  public AuditEvent next(Optional<AuditEvent> last, AuditEntry entry, Instant occurredAt) {
    Objects.requireNonNull(last, "last");
    long sequence = last.map(event -> event.sequence() + 1).orElse(AuditEvent.FIRST_SEQUENCE);
    String prevHash = last.map(AuditEvent::hash).orElse(AuditEvent.NO_PREVIOUS);
    Objects.requireNonNull(entry, "entry");
    Instant at = Objects.requireNonNull(occurredAt, "occurredAt").truncatedTo(ChronoUnit.MICROS);
    String hash = AuditEvent.hashOf(sequence, at, entry, prevHash);
    return new AuditEvent(sequence, at, entry, prevHash, hash);
  }
}
