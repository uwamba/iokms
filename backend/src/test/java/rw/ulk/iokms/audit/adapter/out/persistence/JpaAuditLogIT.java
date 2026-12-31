package rw.ulk.iokms.audit.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.audit.domain.AuditChain;
import rw.ulk.iokms.audit.domain.AuditEntry;
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.audit.domain.ChainVerifier;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * Not transactional on purpose: the log is append-only, so nothing can be rolled back or cleaned
 * up. Each test appends after whatever the log already holds.
 */
@IntegrationTest
class JpaAuditLogIT {

  @Autowired private AuditLog log;
  @Autowired private JdbcTemplate jdbc;

  private final AuditChain chain = new AuditChain();

  private AuditEvent appendNext(String subject) {
    AuditEntry entry = new AuditEntry(new UserId("jdoe"), "ITEM_SAVED", subject, "req-1");
    AuditEvent event = chain.next(log.last(), entry, Instant.now());
    log.append(event);
    return event;
  }

  @Test
  void appendedEventsReadBackAsAnIntactChain() {
    AuditEvent first = appendNext("item:1");
    appendNext("item:2");
    AuditEvent third = appendNext("item:3");

    assertThat(log.last()).contains(third);
    assertThat(log.allInOrder()).contains(first, third);
    assertThat(new ChainVerifier().verify(log.allInOrder()).isIntact()).isTrue();
  }

  @Test
  void theStoredTimeStillMatchesTheHash() {
    AuditEvent event = appendNext("item:time");

    assertThat(log.last().orElseThrow().hashMatches()).isTrue();
    assertThat(log.last()).contains(event);
  }

  @Test
  void anExistingSequenceNumberIsRefused() {
    AuditEvent existing = appendNext("item:dup");
    AuditEvent sameNumber =
        new AuditEvent(
            existing.sequence(),
            existing.occurredAt(),
            existing.entry(),
            existing.prevHash(),
            existing.hash());

    assertThatThrownBy(() -> log.append(sameNumber))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("audit event " + existing.sequence() + " could not be appended");
  }

  @Test
  void theDatabaseRefusesToUpdateDeleteOrTruncateEvents() {
    long sequence = appendNext("item:guarded").sequence();

    assertThatThrownBy(
            () -> jdbc.update("UPDATE audit_event SET subject = 'x' WHERE sequence = ?", sequence))
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("audit_event is append-only: UPDATE is not allowed");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_event WHERE sequence = ?", sequence))
        .hasMessageContaining("audit_event is append-only: DELETE is not allowed");
    assertThatThrownBy(() -> jdbc.execute("TRUNCATE audit_event"))
        .hasMessageContaining("audit_event is append-only: TRUNCATE is not allowed");
    assertThat(log.last().map(AuditEvent::sequence)).isEqualTo(Optional.of(sequence));
  }
}
