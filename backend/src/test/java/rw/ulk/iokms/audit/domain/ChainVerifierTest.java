package rw.ulk.iokms.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.UserId;

/** Every kind of tampering from spec D5 §5, applied to a real chain of five events. */
class ChainVerifierTest {

  private static final Instant START = Instant.parse("2026-12-19T08:00:00Z");

  private final AuditChain chain = new AuditChain();
  private final ChainVerifier verifier = new ChainVerifier();

  /** Events 1 to 5, each acting on item:1 to item:5. */
  private List<AuditEvent> fiveEvents() {
    List<AuditEvent> events = new ArrayList<>();
    Optional<AuditEvent> last = Optional.empty();
    for (int i = 1; i <= 5; i++) {
      AuditEntry entry = new AuditEntry(new UserId("jdoe"), "ITEM_SAVED", "item:" + i, "req-" + i);
      AuditEvent event = chain.next(last, entry, START.plusSeconds(i));
      events.add(event);
      last = Optional.of(event);
    }
    return events;
  }

  /** Same event with another subject, keeping its old (now wrong) hash. */
  private static AuditEvent editedSubject(AuditEvent event, String subject) {
    AuditEntry old = event.entry();
    AuditEntry changed = new AuditEntry(old.actor(), old.action(), subject, old.requestId());
    return new AuditEvent(
        event.sequence(), event.occurredAt(), changed, event.prevHash(), event.hash());
  }

  /** The edited event with its hash recomputed, as a careful attacker would. */
  private static AuditEvent rehashed(AuditEvent event) {
    return new AuditEvent(
        event.sequence(),
        event.occurredAt(),
        event.entry(),
        event.prevHash(),
        event.expectedHash());
  }

  @Test
  void anIntactChainPasses() {
    ChainCheck check = verifier.verify(fiveEvents());

    assertThat(check.isIntact()).isTrue();
    assertThat(check.eventsChecked()).isEqualTo(5);
    assertThat(check.firstBreakAt()).isZero();
    assertThat(check.breakReason()).isEmpty();
  }

  @Test
  void anEmptyLogIsIntact() {
    assertThat(verifier.verify(List.of())).isEqualTo(ChainCheck.intact(0));
  }

  @Test
  void anEditedEventIsAHashMismatchAtThatEvent() {
    List<AuditEvent> events = fiveEvents();
    events.set(2, editedSubject(events.get(2), "item:999"));

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(2, 3, BreakReason.HASH_MISMATCH));
  }

  @Test
  void anEditWithARecomputedHashBreaksTheLinkOfTheNextEvent() {
    List<AuditEvent> events = fiveEvents();
    events.set(2, rehashed(editedSubject(events.get(2), "item:999")));

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(3, 4, BreakReason.BROKEN_LINK));
  }

  @Test
  void aRemovedEventIsASequenceGap() {
    List<AuditEvent> events = fiveEvents();
    events.remove(2);

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(2, 4, BreakReason.SEQUENCE_GAP));
  }

  @Test
  void aRemovedEventWithRenumberingStillBreaksTheLink() {
    List<AuditEvent> events = fiveEvents();
    events.remove(2);
    AuditEvent old4 = events.get(2);
    AuditEvent renumbered =
        new AuditEvent(3, old4.occurredAt(), old4.entry(), old4.prevHash(), old4.hash());
    events.set(2, rehashed(renumbered));

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(2, 3, BreakReason.BROKEN_LINK));
  }

  @Test
  void swappedEventsAreASequenceGapAtTheFirstOne() {
    List<AuditEvent> events = fiveEvents();
    AuditEvent second = events.get(1);
    events.set(1, events.get(2));
    events.set(2, second);

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(1, 3, BreakReason.SEQUENCE_GAP));
  }

  @Test
  void aFirstEventWithAPreviousHashIsABrokenLink() {
    List<AuditEvent> events = fiveEvents();
    AuditEvent first = events.get(0);
    AuditEvent linked =
        new AuditEvent(1, first.occurredAt(), first.entry(), "forged", first.hash());
    events.set(0, rehashed(linked));

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(0, 1, BreakReason.BROKEN_LINK));
  }

  @Test
  void aChainNotStartingAtOneIsASequenceGap() {
    List<AuditEvent> events = fiveEvents();
    events.remove(0);

    assertThat(verifier.verify(events))
        .isEqualTo(ChainCheck.brokenAt(0, 2, BreakReason.SEQUENCE_GAP));
  }

  @Test
  void removingTheNewestEventsIsNotVisibleFromTheChainAlone() {
    // Documented limit (spec D5 §5): covered by the append-only role and external log copies.
    List<AuditEvent> events = fiveEvents();
    events.remove(4);

    assertThat(verifier.verify(events).isIntact()).isTrue();
  }

  @Test
  void rejectsAMissingList() {
    assertThatThrownBy(() -> verifier.verify(null)).isInstanceOf(NullPointerException.class);
  }
}
