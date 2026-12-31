package rw.ulk.iokms.analytics.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.AdminOnly;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.analytics.application.AnalyticsReport.DayCount;
import rw.ulk.iokms.analytics.application.AnalyticsReport.Outcomes;
import rw.ulk.iokms.analytics.application.AnalyticsReport.OverdueItem;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.trust.domain.TrustBadge;

/** Figures for administrators over the last days, counted from today backwards. */
@Service
@Transactional(readOnly = true)
public class AnalyticsQueries {

  static final int MAX_DAYS = 365;

  private final AnalyticsReads reads;
  private final Clock clock;
  private final AnalyticsSettings settings;

  public AnalyticsQueries(AnalyticsReads reads, Clock clock, AnalyticsSettings settings) {
    this.reads = reads;
    this.clock = clock;
    this.settings = settings;
  }

  /**
   * @param days the period, today included: 1 to {@value #MAX_DAYS}
   * @throws rw.ulk.iokms.shared.domain.Forbidden without the admin role
   * @throws InvalidFieldValues on {@code days} outside the allowed range
   */
  public AnalyticsReport report(SignedInUser admin, int days) {
    AdminOnly.require(admin);
    if (days < 1 || days > MAX_DAYS) {
      throw new InvalidFieldValues(
          List.of(new FieldError("days", "must be between 1 and " + MAX_DAYS)));
    }
    LocalDate today = LocalDate.now(clock.withZone(settings.zone()));
    LocalDate first = today.minusDays(days - 1L);
    Instant from = first.atStartOfDay(settings.zone()).toInstant();
    return new AnalyticsReport(
        days,
        perDay(first, today, reads.questionsPerDay(from, settings.zone())),
        outcomes(reads.questionCounts(from)),
        byStatus(reads.itemsByStatus()),
        byBadge(reads.liveTrustScores()),
        reads.dueForReview().stream().map(row -> overdue(row, today)).toList());
  }

  private static List<DayCount> perDay(
      LocalDate first, LocalDate last, Map<LocalDate, Long> counts) {
    return Stream.iterate(first, day -> !day.isAfter(last), day -> day.plusDays(1))
        .map(day -> new DayCount(day, counts.getOrDefault(day, 0L)))
        .toList();
  }

  /** A failed answer had found its sources, so it is taken out of the answered ones. */
  private static Outcomes outcomes(QuestionCounts counts) {
    return new Outcomes(
        Math.max(0, counts.withSources() - counts.failed()),
        counts.nothingFound(),
        counts.failed());
  }

  private static Map<ItemStatus, Long> byStatus(Map<String, Long> counts) {
    return everyOne(ItemStatus.class, status -> counts.getOrDefault(status.name(), 0L));
  }

  private static Map<TrustBadge, Long> byBadge(List<Double> scores) {
    Map<TrustBadge, Long> counted =
        scores.stream().collect(Collectors.groupingBy(TrustBadge::of, Collectors.counting()));
    return everyOne(TrustBadge.class, badge -> counted.getOrDefault(badge, 0L));
  }

  /** Every constant of the enum, in declaration order, so a zero still shows. */
  private static <E extends Enum<E>> Map<E, Long> everyOne(Class<E> type, Function<E, Long> count) {
    return Arrays.stream(type.getEnumConstants())
        .collect(Collectors.toMap(e -> e, count, (a, b) -> a, () -> new EnumMap<>(type)));
  }

  private OverdueItem overdue(OverdueRow row, LocalDate today) {
    LocalDate dueSince = LocalDate.ofInstant(row.dueAt(), settings.zone());
    return new OverdueItem(
        row.id(),
        row.title(),
        row.ownerName(),
        dueSince,
        Math.max(0, ChronoUnit.DAYS.between(dueSince, today)));
  }
}
