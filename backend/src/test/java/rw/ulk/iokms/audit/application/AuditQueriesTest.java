package rw.ulk.iokms.audit.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.domain.AuditChain;
import rw.ulk.iokms.audit.domain.AuditEntry;
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.audit.domain.BreakReason;
import rw.ulk.iokms.audit.domain.ChainCheck;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.UserId;

class AuditQueriesTest {

  private static final SignedInUser ADMIN =
      new SignedInUser(new UserId("kc-gina"), "gina", "Gina", Set.of("admin"), Set.of());
  private static final SignedInUser READER =
      new SignedInUser(new UserId("kc-dan"), "dan", "Dan", Set.of("reader"), Set.of());

  private final List<String> asked = new ArrayList<>();
  private final List<AuditEvent> chain = new ArrayList<>();

  private final AuditReads reads =
      (action, page, size) -> {
        asked.add(action.orElse("-") + " " + page + " " + size);
        return new AuditPage(List.of(), 0);
      };

  private final AuditLog log =
      new AuditLog() {
        @Override
        public void append(AuditEvent event) {
          chain.add(event);
        }

        @Override
        public void lockForAppend() {
          // a list needs no lock
        }

        @Override
        public Optional<AuditEvent> last() {
          return chain.isEmpty() ? Optional.empty() : Optional.of(chain.get(chain.size() - 1));
        }

        @Override
        public List<AuditEvent> allInOrder() {
          return chain;
        }
      };

  private final AuditQueries queries = new AuditQueries(reads, log);

  private void append(String action) {
    log.append(
        new AuditChain()
            .next(
                log.last(),
                new AuditEntry(new UserId("kc-alice"), action, "item:1", ""),
                Instant.parse("2026-12-30T08:00:00Z")));
  }

  @Test
  void aPageIsAskedWithTheActionFilterAndSafeLimits() {
    queries.entries(ADMIN, " ITEM_APPROVED ", 2, 50);
    queries.entries(ADMIN, "", -1, 0);
    queries.entries(ADMIN, null, 0, 5000);
    queries.entries(ADMIN, null, 0, 200);

    assertThat(asked).containsExactly("ITEM_APPROVED 2 50", "- 0 1", "- 0 200", "- 0 200");
  }

  @Test
  void anIntactChainIsReportedIntact() {
    append("ITEM_CREATED");
    append("ITEM_APPROVED");

    ChainCheck check = queries.check(ADMIN);

    assertThat(check.isIntact()).isTrue();
    assertThat(check.eventsChecked()).isEqualTo(2);
  }

  @Test
  void aTamperedEntryIsFoundWithItsSequence() {
    append("ITEM_CREATED");
    append("ITEM_APPROVED");
    AuditEvent second = chain.get(1);
    chain.set(
        1,
        new AuditEvent(
            second.sequence(),
            second.occurredAt(),
            new AuditEntry(new UserId("kc-mallory"), "ITEM_APPROVED", "item:1", ""),
            second.prevHash(),
            second.hash()));

    ChainCheck check = queries.check(ADMIN);

    assertThat(check.firstBreakAt()).isEqualTo(2);
    assertThat(check.reason()).isEqualTo(BreakReason.HASH_MISMATCH);
  }

  @Test
  void onlyAdminsMayReadTheLog() {
    assertThatThrownBy(() -> queries.entries(READER, null, 0, 50)).isInstanceOf(Forbidden.class);
    assertThatThrownBy(() -> queries.check(READER)).isInstanceOf(Forbidden.class);
    assertThat(asked).isEmpty();
  }
}
