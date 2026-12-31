package rw.ulk.iokms.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.analytics.application.AnalyticsReport.DayCount;
import rw.ulk.iokms.analytics.application.AnalyticsReport.Outcomes;
import rw.ulk.iokms.analytics.application.AnalyticsReport.OverdueItem;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.trust.domain.TrustBadge;

class AnalyticsQueriesTest {

  private static final SignedInUser ADMIN =
      new SignedInUser(new UserId("kc-gina"), "gina", "Gina", Set.of("admin"), Set.of());
  private static final ZoneId KIGALI = ZoneId.of("Africa/Kigali");

  /** 30 Dec 2026 at 23:30 UTC: already 31 Dec in Kigali. */
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-30T23:30:00Z"), ZoneOffset.UTC);

  private final Map<LocalDate, Long> perDay = new HashMap<>();
  private final Map<String, Long> statuses = new HashMap<>();
  private final List<Double> scores = new ArrayList<>();
  private final List<OverdueRow> due = new ArrayList<>();
  private final List<Instant> froms = new ArrayList<>();
  private QuestionCounts counts = new QuestionCounts(0, 0, 0);

  private final AnalyticsReads reads =
      new AnalyticsReads() {
        @Override
        public Map<LocalDate, Long> questionsPerDay(Instant from, ZoneId zone) {
          froms.add(from);
          return perDay;
        }

        @Override
        public QuestionCounts questionCounts(Instant from) {
          froms.add(from);
          return counts;
        }

        @Override
        public Map<String, Long> itemsByStatus() {
          return statuses;
        }

        @Override
        public List<Double> liveTrustScores() {
          return scores;
        }

        @Override
        public List<OverdueRow> dueForReview() {
          return due;
        }
      };

  private final AnalyticsQueries queries =
      new AnalyticsQueries(reads, CLOCK, new AnalyticsSettings(KIGALI));

  @Test
  void everyDayOfThePeriodIsListedInTheZoneWithZerosIncluded() {
    perDay.put(LocalDate.parse("2026-12-29"), 4L);
    perDay.put(LocalDate.parse("2026-12-31"), 2L);

    AnalyticsReport report = queries.report(ADMIN, 3);

    assertThat(report.periodDays()).isEqualTo(3);
    assertThat(report.questionsPerDay())
        .containsExactly(
            new DayCount(LocalDate.parse("2026-12-29"), 4),
            new DayCount(LocalDate.parse("2026-12-30"), 0),
            new DayCount(LocalDate.parse("2026-12-31"), 2));
    assertThat(froms)
        .as("the period starts at midnight in Kigali, two days before today")
        .containsOnly(Instant.parse("2026-12-28T22:00:00Z"));
  }

  @Test
  void aFailedAnswerIsNotCountedAsAnswered() {
    counts = new QuestionCounts(10, 3, 2);

    assertThat(queries.report(ADMIN, 30).outcomes()).isEqualTo(new Outcomes(8, 3, 2));
  }

  @Test
  void answeredNeverGoesBelowZero() {
    counts = new QuestionCounts(1, 0, 2);

    assertThat(queries.report(ADMIN, 30).outcomes().answered()).isZero();
  }

  @Test
  void everyStatusAndEveryBadgeIsListedWithZerosIncluded() {
    statuses.put("PUBLISHED", 12L);
    statuses.put("DRAFT", 3L);
    scores.addAll(List.of(0.9, 0.75, 0.74, 0.5, 0.49));

    AnalyticsReport report = queries.report(ADMIN, 30);

    assertThat(report.itemsByStatus())
        .containsExactly(
            Map.entry(ItemStatus.DRAFT, 3L),
            Map.entry(ItemStatus.IN_REVIEW, 0L),
            Map.entry(ItemStatus.PUBLISHED, 12L),
            Map.entry(ItemStatus.DUE_FOR_REVIEW, 0L),
            Map.entry(ItemStatus.ARCHIVED, 0L));
    assertThat(report.trustBadges())
        .containsExactly(
            Map.entry(TrustBadge.HIGH, 2L),
            Map.entry(TrustBadge.MEDIUM, 2L),
            Map.entry(TrustBadge.LOW, 1L));
  }

  @Test
  void overdueItemsShowTheDayTheyFellDueAndHowLongAgo() {
    UUID id = UUID.randomUUID();
    due.add(
        new OverdueRow(id, "Mail server failover", "Alice", Instant.parse("2026-08-19T23:00:00Z")));

    assertThat(queries.report(ADMIN, 30).overdueItems())
        .containsExactly(
            new OverdueItem(
                id, "Mail server failover", "Alice", LocalDate.parse("2026-08-20"), 133));
  }

  @Test
  void anItemDueLaterTodayIsZeroDaysOverdue() {
    due.add(new OverdueRow(UUID.randomUUID(), "T", "A", Instant.parse("2027-01-02T00:00:00Z")));

    assertThat(queries.report(ADMIN, 30).overdueItems().get(0).daysOverdue()).isZero();
  }

  @Test
  void thePeriodIsOneToThreeHundredSixtyFiveDays() {
    assertThat(queries.report(ADMIN, 1).questionsPerDay()).hasSize(1);
    assertThat(queries.report(ADMIN, 365).questionsPerDay()).hasSize(365);
    for (int days : new int[] {0, 366}) {
      assertThatThrownBy(() -> queries.report(ADMIN, days))
          .isInstanceOfSatisfying(
              InvalidFieldValues.class,
              e ->
                  assertThat(e.errors())
                      .containsExactly(new FieldError("days", "must be between 1 and 365")));
    }
  }

  @Test
  void onlyAdminsSeeTheFigures() {
    SignedInUser reader =
        new SignedInUser(new UserId("kc-dan"), "dan", "Dan", Set.of("reader"), Set.of());

    assertThatThrownBy(() -> queries.report(reader, 30)).isInstanceOf(Forbidden.class);
  }
}
