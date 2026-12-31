package rw.ulk.iokms.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.UserId;

class AuditChainTest {

  private static final Instant AT = Instant.parse("2026-12-19T08:00:00Z");
  private static final AuditEntry APPROVED =
      new AuditEntry(new UserId("jdoe"), "ITEM_APPROVED", "item:42", "req-1");

  private final AuditChain chain = new AuditChain();

  @Test
  void firstEventHasSequenceOneAndNoPreviousHash() {
    AuditEvent first = chain.next(Optional.empty(), APPROVED, AT);

    assertThat(first.sequence()).isEqualTo(1);
    assertThat(first.prevHash()).isEqualTo(AuditEvent.NO_PREVIOUS).isEmpty();
    assertThat(first.occurredAt()).isEqualTo(AT);
    assertThat(first.entry()).isEqualTo(APPROVED);
    assertThat(first.hashMatches()).isTrue();
  }

  /**
   * Reference value computed outside Java: {@code printf
   * '1:120:2026-12-19T08:00:00Z4:jdoe13:ITEM_APPROVED7:item:425:req-10:' | sha256sum}.
   */
  @Test
  void hashMatchesAKnownValue() {
    assertThat(chain.next(Optional.empty(), APPROVED, AT).hash())
        .isEqualTo("59252416e26306888dec62ca8c82807cbbe55d6507cd963bb30eac1e86f89c9f");
  }

  @Test
  void nextEventLinksToTheHashOfTheLastOne() {
    AuditEvent first = chain.next(Optional.empty(), APPROVED, AT);

    AuditEvent second = chain.next(Optional.of(first), APPROVED, AT.plusSeconds(5));

    assertThat(second.sequence()).isEqualTo(2);
    assertThat(second.prevHash()).isEqualTo(first.hash());
    assertThat(second.hash()).isNotEqualTo(first.hash());
    assertThat(second.hashMatches()).isTrue();
  }

  @Test
  void cutsTheTimeToMicrosecondsBeforeHashingBecausePostgresqlStoresNoFiner() {
    Instant withNanos = Instant.parse("2026-12-19T08:00:00.123456789Z");

    AuditEvent event = chain.next(Optional.empty(), APPROVED, withNanos);

    assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-19T08:00:00.123456Z"));
    assertThat(event.hashMatches()).isTrue();
  }

  @Test
  void rejectsMissingArguments() {
    assertThatThrownBy(() -> chain.next(null, APPROVED, AT))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> chain.next(Optional.empty(), null, AT))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> chain.next(Optional.empty(), APPROVED, null))
        .isInstanceOf(NullPointerException.class);
  }
}
