package rw.ulk.iokms.audit.domain;

import java.time.Instant;
import java.util.Objects;
import rw.ulk.iokms.shared.domain.Sha256;

/**
 * One entry of the audit log, linked to the one before it (spec D5 §5). Never changed.
 *
 * @param sequence 1 for the first event, then one more for each
 * @param prevHash hash of the previous event; empty for the first
 * @param hash SHA-256 of this event's content and {@code prevHash}
 */
public record AuditEvent(
    long sequence, Instant occurredAt, AuditEntry entry, String prevHash, String hash) {

  /** Sequence number of the first event. */
  public static final long FIRST_SEQUENCE = 1;

  /** {@code prevHash} of the first event. */
  public static final String NO_PREVIOUS = "";

  public AuditEvent {
    if (sequence < FIRST_SEQUENCE) {
      throw new IllegalArgumentException("sequence must be at least 1: " + sequence);
    }
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(entry, "entry");
    Objects.requireNonNull(prevHash, "prevHash");
    Objects.requireNonNull(hash, "hash");
  }

  /** The hash of an event with this content and {@code prevHash}. */
  public static String hashOf(
      long sequence, Instant occurredAt, AuditEntry entry, String prevHash) {
    return Sha256.hex(
        Long.toString(sequence),
        occurredAt.toString(),
        entry.actor().value(),
        entry.action(),
        entry.subject(),
        entry.requestId(),
        prevHash);
  }

  /** The hash this event must have, recomputed from its content and {@code prevHash}. */
  public String expectedHash() {
    return hashOf(sequence, occurredAt, entry, prevHash);
  }

  /** True when the stored hash still matches the content: false means it was changed. */
  public boolean hashMatches() {
    return hash.equals(expectedHash());
  }
}
