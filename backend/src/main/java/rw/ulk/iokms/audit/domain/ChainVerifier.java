package rw.ulk.iokms.audit.domain;

import java.util.List;
import java.util.Objects;

/**
 * Recomputes every hash of the audit log in order and reports the first break (spec D5 §5).
 *
 * <p>Detects an edited event, a removed or reordered event, and an edit whose hash was recomputed
 * (the next event's link breaks).
 *
 * <p>Limits, as the spec states: removing the newest events, or rebuilding the whole chain with
 * database administrator rights, cannot be seen from the chain alone. The append-only database role
 * and copies of the log kept outside the application cover those cases.
 */
public final class ChainVerifier {

  /**
   * Verifies the log from its first event.
   *
   * @param events the whole log, ordered by sequence as stored
   */
  public ChainCheck verify(List<AuditEvent> events) {
    Objects.requireNonNull(events, "events");
    AuditEvent previous = null;
    int valid = 0;
    for (AuditEvent event : events) {
      long expectedSequence =
          previous == null ? AuditEvent.FIRST_SEQUENCE : previous.sequence() + 1;
      String expectedLink = previous == null ? AuditEvent.NO_PREVIOUS : previous.hash();
      if (event.sequence() != expectedSequence) {
        return ChainCheck.brokenAt(valid, event.sequence(), BreakReason.SEQUENCE_GAP);
      }
      if (!event.prevHash().equals(expectedLink)) {
        return ChainCheck.brokenAt(valid, event.sequence(), BreakReason.BROKEN_LINK);
      }
      if (!event.hashMatches()) {
        return ChainCheck.brokenAt(valid, event.sequence(), BreakReason.HASH_MISMATCH);
      }
      previous = event;
      valid++;
    }
    return ChainCheck.intact(valid);
  }
}
