package rw.ulk.iokms.analytics.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** The raw figures; {@link AnalyticsQueries} turns them into the report. */
public interface AnalyticsReads {

  /** Questions asked since {@code from}, by day in {@code zone}; days without any are left out. */
  Map<LocalDate, Long> questionsPerDay(Instant from, ZoneId zone);

  QuestionCounts questionCounts(Instant from);

  /** Items by status name; statuses without items are left out. */
  Map<String, Long> itemsByStatus();

  /** The stored trust scores of live items (published or due for review) that have one. */
  List<Double> liveTrustScores();

  /** Items due for review, the longest overdue first. */
  List<OverdueRow> dueForReview();
}
