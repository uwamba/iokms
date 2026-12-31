package rw.ulk.iokms.audit.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.audit.domain.ChainVerifier;
import rw.ulk.iokms.shared.domain.UserId;

class AuditRecorderTest {

  private static final Instant NOW = Instant.parse("2026-12-30T08:00:00.123456789Z");

  /** Records the order of calls, so the test can check the lock comes first. */
  private static final class RecordingLog implements AuditLog {
    final List<String> calls = new ArrayList<>();
    final List<AuditEvent> events = new ArrayList<>();

    @Override
    public void append(AuditEvent event) {
      calls.add("append");
      events.add(event);
    }

    @Override
    public void lockForAppend() {
      calls.add("lock");
    }

    @Override
    public Optional<AuditEvent> last() {
      calls.add("last");
      return events.isEmpty() ? Optional.empty() : Optional.of(events.get(events.size() - 1));
    }

    @Override
    public List<AuditEvent> allInOrder() {
      return List.copyOf(events);
    }
  }

  private final RecordingLog log = new RecordingLog();
  private final AuditRecorder recorder = new AuditRecorder(log, Clock.fixed(NOW, ZoneOffset.UTC));

  @AfterEach
  void clearLogContext() {
    MDC.clear();
  }

  @Test
  void locksBeforeReadingTheLastEventAndAppending() {
    recorder.record(new UserId("kc-alice"), "ITEM_CREATED", "item:1");

    assertThat(log.calls).containsExactly("lock", "last", "append");
  }

  @Test
  void eachEntryExtendsTheChain() {
    recorder.record(new UserId("kc-alice"), "ITEM_CREATED", "item:1");
    recorder.record(new UserId("kc-bob"), "ITEM_APPROVED", "item:1");

    assertThat(log.events).extracting(AuditEvent::sequence).containsExactly(1L, 2L);
    assertThat(new ChainVerifier().verify(log.events).isIntact()).isTrue();
  }

  @Test
  void theEntryHoldsWhoWhatWhenAndTheRequestId() {
    MDC.put(AuditRecorder.REQUEST_ID, "req-9");

    recorder.record(new UserId("kc-bob"), "ITEM_APPROVED", "item:7");

    AuditEvent event = log.events.get(0);
    assertThat(event.entry().actor()).isEqualTo(new UserId("kc-bob"));
    assertThat(event.entry().action()).isEqualTo("ITEM_APPROVED");
    assertThat(event.entry().subject()).isEqualTo("item:7");
    assertThat(event.entry().requestId()).isEqualTo("req-9");
    assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-30T08:00:00.123456Z"));
  }

  @Test
  void outsideARequestTheRequestIdIsEmpty() {
    recorder.record(new UserId("kc-system"), "REVIEW_DUE", "item:7");

    assertThat(log.events.get(0).entry().requestId()).isEmpty();
  }
}
