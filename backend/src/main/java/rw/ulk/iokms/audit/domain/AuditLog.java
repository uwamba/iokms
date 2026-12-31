package rw.ulk.iokms.audit.domain;

import java.util.List;
import java.util.Optional;

/**
 * The append-only store of audit events (outbound port; spec D5 §5).
 *
 * <p>It only stores: building the next event is {@link AuditChain}'s job. Two writers appending the
 * same sequence number cannot both succeed, so the chain never forks.
 */
public interface AuditLog {

  /**
   * Stores a new event.
   *
   * @throws IllegalStateException when an event with that sequence number already exists
   */
  void append(AuditEvent event);

  /**
   * Holds the log for the rest of the current transaction, so that reading the newest event and
   * appending the next one cannot interleave with another writer. Call it inside a transaction.
   */
  void lockForAppend();

  /** The newest event; empty when the log is empty. */
  Optional<AuditEvent> last();

  /** Every event, ordered by sequence, for {@link ChainVerifier}. */
  List<AuditEvent> allInOrder();
}
