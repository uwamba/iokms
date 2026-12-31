package rw.ulk.iokms.analytics.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.trust.domain.TrustBadge;

/**
 * The analytics screen ({@code docs/api-contract.md}).
 *
 * @param questionsPerDay one entry for each day of the period, oldest first, zeros included
 * @param itemsByStatus every status, zeros included
 * @param trustBadges live items by badge, every badge, zeros included
 */
public record AnalyticsReport(
    int periodDays,
    List<DayCount> questionsPerDay,
    Outcomes outcomes,
    Map<ItemStatus, Long> itemsByStatus,
    Map<TrustBadge, Long> trustBadges,
    List<OverdueItem> overdueItems) {

  public AnalyticsReport {
    questionsPerDay = List.copyOf(questionsPerDay);
    overdueItems = List.copyOf(overdueItems);
  }

  public record DayCount(LocalDate date, long count) {}

  public record Outcomes(long answered, long nothingFound, long failed) {}

  public record OverdueItem(
      UUID id, String title, String ownerName, LocalDate dueSince, long daysOverdue) {}
}
