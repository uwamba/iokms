package rw.ulk.iokms.audit.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.application.AuditEventView;
import rw.ulk.iokms.audit.application.AuditPage;
import rw.ulk.iokms.audit.application.AuditQueries;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.shared.domain.UserId;

@IntegrationTest
@Transactional
class JdbcAuditReadsIT {

  private static final SignedInUser ADMIN =
      new SignedInUser(new UserId("admin-it"), "gina", "Gina", Set.of("admin"), Set.of());

  @Autowired private AuditRecorder recorder;
  @Autowired private AuditQueries queries;
  @Autowired private JdbcTemplate jdbc;

  /** An action only this test uses, so the filter isolates its entries. */
  private final String action =
      "TEST_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

  private UserId alice;

  @BeforeEach
  void entries() {
    alice = new UserId(TestData.user(jdbc, TestData.department(jdbc)));
    jdbc.update("UPDATE app_user SET display_name = 'Alice Uwase' WHERE id = ?", alice.value());
    recorder.record(alice, action, "item:1");
    recorder.record(new UserId("system"), action, "item:2");
    recorder.record(alice, action, "item:3");
  }

  @Test
  void theEntriesOfAnActionComeNewestFirstWithTheActorsName() {
    AuditPage page = queries.entries(ADMIN, action, 0, 50);

    assertThat(page.total()).isEqualTo(3);
    assertThat(page.events())
        .extracting(AuditEventView::subject)
        .containsExactly("item:3", "item:2", "item:1");
    assertThat(page.events())
        .extracting(AuditEventView::actorName)
        .containsExactly("Alice Uwase", null, "Alice Uwase");
    AuditEventView newest = page.events().get(0);
    assertThat(newest.actor()).isEqualTo(alice.value());
    assertThat(newest.action()).isEqualTo(action);
    assertThat(newest.requestId()).isEmpty();
    assertThat(newest.sequence()).isGreaterThan(page.events().get(1).sequence());
    assertThat(newest.occurredAt()).isNotNull();
  }

  @Test
  void pagesSplitTheEntriesAndTheTotalCountsThemAll() {
    assertThat(queries.entries(ADMIN, action, 0, 2).events())
        .extracting(AuditEventView::subject)
        .containsExactly("item:3", "item:2");
    AuditPage second = queries.entries(ADMIN, action, 1, 2);
    assertThat(second.events()).extracting(AuditEventView::subject).containsExactly("item:1");
    assertThat(second.total()).isEqualTo(3);
  }

  @Test
  void withoutAFilterTheNewestEntriesOfAllActionsCome() {
    AuditPage page = queries.entries(ADMIN, null, 0, 3);

    assertThat(page.events())
        .extracting(AuditEventView::subject)
        .containsExactly("item:3", "item:2", "item:1");
    assertThat(page.total()).isGreaterThanOrEqualTo(3);
  }

  @Test
  void theRealChainIsIntact() {
    var check = queries.check(ADMIN);

    assertThat(check.isIntact()).isTrue();
    assertThat(check.eventsChecked()).isGreaterThanOrEqualTo(3);
  }
}
