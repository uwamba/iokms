package rw.ulk.iokms.analytics.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.analytics.application.AnalyticsQueries;
import rw.ulk.iokms.analytics.application.AnalyticsReport;
import rw.ulk.iokms.analytics.application.AnalyticsReport.OverdueItem;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.trust.domain.TrustBadge;

/**
 * Each figure from known rows. Other tests leave committed rows behind, so each check compares the
 * report before and after this test's own rows.
 */
@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class JdbcAnalyticsIT {

  private static final SignedInUser ADMIN =
      new SignedInUser(new UserId("admin-it"), "gina", "Gina", Set.of("admin"), Set.of());
  private static final UserId ASKER = new UserId("asker-it");

  @Autowired private AnalyticsQueries analytics;
  @Autowired private AuditRecorder audit;
  @Autowired private PublishedItems items;
  @Autowired private JdbcTemplate jdbc;

  private AnalyticsReport before;

  @BeforeEach
  void before() {
    items.freshDepartment();
    before = analytics.report(ADMIN, 7);
  }

  private static long today(AnalyticsReport report) {
    LocalDate today = LocalDate.now(ZoneId.of("Africa/Kigali"));
    return report.questionsPerDay().stream()
        .filter(day -> day.date().equals(today))
        .findFirst()
        .orElseThrow()
        .count();
  }

  @Test
  void questionsAreCountedTodayAndSplitByOutcome() {
    audit.record(ASKER, "QUESTION_ASKED", "question: mail? | items: 1c55,b51c");
    audit.record(ASKER, "QUESTION_ASKED", "question: dns? | items: 1c55");
    audit.record(ASKER, "QUESTION_ASKED", "question: canteen? | items: ");
    audit.record(ASKER, "ANSWER_FAILED", "question: dns?");

    AnalyticsReport after = analytics.report(ADMIN, 7);

    assertThat(after.questionsPerDay()).hasSize(7);
    assertThat(today(after) - today(before)).isEqualTo(3);
    assertThat(after.outcomes().answered() - before.outcomes().answered()).isEqualTo(1);
    assertThat(after.outcomes().nothingFound() - before.outcomes().nothingFound()).isEqualTo(1);
    assertThat(after.outcomes().failed() - before.outcomes().failed()).isEqualTo(1);
  }

  @Test
  void itemsAreCountedByStatusAndLiveOnesByBadge() {
    ItemId published = items.published("Switch the MX record.");
    items.draft("A draft.");
    jdbc.update("UPDATE knowledge_item SET trust_score = 0.3 WHERE id = ?", published.value());

    AnalyticsReport after = analytics.report(ADMIN, 7);

    assertThat(change(after, before, ItemStatus.PUBLISHED)).isEqualTo(1);
    assertThat(change(after, before, ItemStatus.DRAFT)).isEqualTo(1);
    assertThat(change(after, before, ItemStatus.ARCHIVED)).isZero();
    assertThat(after.trustBadges().get(TrustBadge.LOW) - before.trustBadges().get(TrustBadge.LOW))
        .isEqualTo(1);
  }

  @Test
  void anItemDueForReviewIsListedWithItsOwnerAndHowLongAgo() {
    ItemId id = items.published("Switch the MX record.");
    jdbc.update(
        "UPDATE knowledge_item SET status = 'DUE_FOR_REVIEW',"
            + " review_due_at = now() - interval '10 days' WHERE id = ?",
        id.value());
    jdbc.update(
        "UPDATE app_user SET display_name = 'Alice Uwase' WHERE id = ?",
        items.author().id().value());

    OverdueItem overdue =
        analytics.report(ADMIN, 7).overdueItems().stream()
            .filter(item -> item.id().equals(id.value()))
            .findFirst()
            .orElseThrow();

    assertThat(overdue.title()).isEqualTo("Core database recovery");
    assertThat(overdue.ownerName()).isEqualTo("Alice Uwase");
    assertThat(overdue.daysOverdue()).isBetween(9L, 10L);
  }

  private static long change(AnalyticsReport after, AnalyticsReport before, ItemStatus status) {
    return after.itemsByStatus().get(status) - before.itemsByStatus().get(status);
  }
}
