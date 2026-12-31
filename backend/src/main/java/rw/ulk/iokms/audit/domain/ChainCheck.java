package rw.ulk.iokms.audit.domain;

import java.util.Optional;

/**
 * Result of verifying the audit chain.
 *
 * @param eventsChecked events found valid before the first break, or all of them when intact
 * @param firstBreakAt sequence number of the first broken event; 0 when intact
 * @param reason why it broke; null when intact (use {@link #breakReason()})
 */
public record ChainCheck(int eventsChecked, long firstBreakAt, BreakReason reason) {

  public ChainCheck {
    if (eventsChecked < 0) {
      throw new IllegalArgumentException("eventsChecked must not be negative");
    }
    if ((reason == null) != (firstBreakAt == 0)) {
      throw new IllegalArgumentException("a break needs both a position and a reason");
    }
  }

  public static ChainCheck intact(int eventsChecked) {
    return new ChainCheck(eventsChecked, 0, null);
  }

  public static ChainCheck brokenAt(int eventsChecked, long sequence, BreakReason reason) {
    return new ChainCheck(eventsChecked, sequence, reason);
  }

  public boolean isIntact() {
    return reason == null;
  }

  public Optional<BreakReason> breakReason() {
    return Optional.ofNullable(reason);
  }
}
