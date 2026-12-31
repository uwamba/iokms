package rw.ulk.iokms.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import rw.ulk.iokms.shared.domain.UserId;

/** Construction rules of the audit value types. */
class AuditValuesTest {

  private static final UserId ACTOR = new UserId("jdoe");
  private static final AuditEntry ENTRY = new AuditEntry(ACTOR, "ITEM_SAVED", "item:1", "");
  private static final Instant AT = Instant.parse("2026-12-19T08:00:00Z");

  @Test
  void entryAcceptsAnEmptyRequestIdForWorkerJobs() {
    assertThat(ENTRY.requestId()).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = " ")
  void entryNeedsAnActionAndASubject(String blank) {
    assertThatThrownBy(() -> new AuditEntry(ACTOR, blank, "item:1", ""))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("action must not be blank");
    assertThatThrownBy(() -> new AuditEntry(ACTOR, "ITEM_SAVED", blank, ""))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("subject must not be blank");
  }

  @Test
  void entryNeedsAnActorAndARequestId() {
    assertThatThrownBy(() -> new AuditEntry(null, "ITEM_SAVED", "item:1", ""))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new AuditEntry(ACTOR, "ITEM_SAVED", "item:1", null))
        .isInstanceOf(NullPointerException.class);
  }

  @ParameterizedTest
  @ValueSource(longs = {0, -1})
  void eventSequenceStartsAtOne(long sequence) {
    assertThatThrownBy(() -> new AuditEvent(sequence, AT, ENTRY, "", "h"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("sequence must be at least 1: " + sequence);
  }

  @Test
  void eventRejectsMissingParts() {
    assertThatThrownBy(() -> new AuditEvent(1, null, ENTRY, "", "h"))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new AuditEvent(1, AT, null, "", "h"))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new AuditEvent(1, AT, ENTRY, null, "h"))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new AuditEvent(1, AT, ENTRY, "", null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void hashCoversEveryPartOfTheEvent() {
    String base = AuditEvent.hashOf(1, AT, ENTRY, "");

    assertThat(AuditEvent.hashOf(2, AT, ENTRY, "")).isNotEqualTo(base);
    assertThat(AuditEvent.hashOf(1, AT.plusSeconds(1), ENTRY, "")).isNotEqualTo(base);
    assertThat(AuditEvent.hashOf(1, AT, ENTRY, "x")).isNotEqualTo(base);
    assertThat(hashWith(new AuditEntry(new UserId("other"), "ITEM_SAVED", "item:1", "")))
        .isNotEqualTo(base);
    assertThat(hashWith(new AuditEntry(ACTOR, "ITEM_DELETED", "item:1", ""))).isNotEqualTo(base);
    assertThat(hashWith(new AuditEntry(ACTOR, "ITEM_SAVED", "item:2", ""))).isNotEqualTo(base);
    assertThat(hashWith(new AuditEntry(ACTOR, "ITEM_SAVED", "item:1", "r"))).isNotEqualTo(base);
  }

  private static String hashWith(AuditEntry entry) {
    return AuditEvent.hashOf(1, AT, entry, "");
  }

  @Test
  void checkNeedsBothAPositionAndAReasonForABreak() {
    assertThatThrownBy(() -> new ChainCheck(0, 3, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("a break needs both a position and a reason");
    assertThatThrownBy(() -> new ChainCheck(0, 0, BreakReason.HASH_MISMATCH))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ChainCheck(-1, 0, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("eventsChecked must not be negative");
  }

  @Test
  void brokenCheckReportsItsReason() {
    ChainCheck check = ChainCheck.brokenAt(2, 3, BreakReason.BROKEN_LINK);

    assertThat(check.isIntact()).isFalse();
    assertThat(check.breakReason()).contains(BreakReason.BROKEN_LINK);
    assertThat(check.firstBreakAt()).isEqualTo(3);
    assertThat(check.eventsChecked()).isEqualTo(2);
  }
}
