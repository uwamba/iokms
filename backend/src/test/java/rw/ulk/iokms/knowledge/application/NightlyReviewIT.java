package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.trust.application.TrustAssessor;
import rw.ulk.iokms.trust.domain.TrustBadge;
import rw.ulk.iokms.trust.domain.TrustScore;

/** The nightly review check on the real database (spec D4 §4). */
@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class NightlyReviewIT {

  @Autowired private NightlyReviewHandler nightly;
  @Autowired private UpkeepCommands upkeep;
  @Autowired private KnowledgeItemRepository repository;
  @Autowired private TrustAssessor trust;
  @Autowired private PublishedItems items;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void department() {
    items.freshDepartment();
  }

  /** Published 120 days ago with a 90-day cycle, so it fell due 30 days ago. */
  private ItemId overdue() {
    ItemId id = items.published("Switch the MX record to the standby mail server.");
    jdbc.update(
        "UPDATE review SET decided_at = now() - interval '120 days'"
            + " WHERE version_id IN (SELECT id FROM knowledge_version WHERE item_id = ?)",
        id.value());
    jdbc.update(
        "UPDATE knowledge_item SET review_due_at = now() - interval '30 days' WHERE id = ?",
        id.value());
    return id;
  }

  private void runTheNight() {
    nightly.handle(Job.of(JobType.NIGHTLY_REVIEW, UUID.randomUUID(), Map.of()));
  }

  private int reminders(ItemId id) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM notification WHERE item_id = ? AND recipient_id = ?"
            + " AND kind = 'REVIEW_DUE' AND read_at IS NULL",
        Integer.class,
        id.value(),
        items.author().id().value());
  }

  private int queued(JobType type, ItemId id) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM outbox_event"
            + " WHERE event_type = ? AND aggregate_id = ? AND sent_at IS NULL",
        Integer.class,
        type.name(),
        id.value());
  }

  private int audited(String action, ItemId id) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE action = ? AND subject = ?",
        Integer.class,
        action,
        "item:" + id.value());
  }

  @Test
  void anOverdueItemIsFlaggedRescoredLowerAndItsOwnerRemindedOnce() {
    ItemId id = overdue();
    ItemId current = items.published("A runbook reviewed on time.");
    int refreshBefore = queued(JobType.TRUST_REFRESH, id);

    runTheNight();

    assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    assertThat(repository.findById(current).orElseThrow().status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(reminders(id)).isEqualTo(1);
    assertThat(reminders(current)).isZero();
    assertThat(audited("ITEM_MARKED_DUE", id)).isEqualTo(1);
    assertThat(queued(JobType.TRUST_REFRESH, id)).isEqualTo(refreshBefore + 1);

    TrustScore score = trust.assess(id).orElseThrow();
    assertThat(score.value())
        .as("freshness 2/3 (30 days past a 90-day cycle) and verification 1/2 while due")
        .isCloseTo(0.6625, offset(0.001));
    assertThat(score.badge()).isEqualTo(TrustBadge.MEDIUM);
  }

  @Test
  void aSecondNightRemindsNobodyAgainButRescoresTheDueItem() {
    ItemId id = overdue();
    runTheNight();
    int refreshAfterFirst = queued(JobType.TRUST_REFRESH, id);

    runTheNight();

    assertThat(reminders(id)).isEqualTo(1);
    assertThat(audited("ITEM_MARKED_DUE", id)).isEqualTo(1);
    assertThat(queued(JobType.TRUST_REFRESH, id)).isEqualTo(refreshAfterFirst + 1);
  }

  @Test
  void confirmingPublishesItAgainWithFullFreshnessAndANewReviewDate() {
    ItemId id = overdue();
    runTheNight();

    upkeep.confirm(items.author(), id);

    assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(
            jdbc.queryForObject(
                "SELECT review_due_at > now() + interval '89 days'"
                    + " FROM knowledge_item WHERE id = ?",
                Boolean.class,
                id.value()))
        .isTrue();
    TrustScore score = trust.assess(id).orElseThrow();
    assertThat(score.value()).isCloseTo(0.8875, offset(0.001));
    assertThat(score.badge()).isEqualTo(TrustBadge.HIGH);
    assertThat(audited("ITEM_CONFIRMED", id)).isEqualTo(1);
  }

  @Test
  void aRetiredItemLeavesTheNightlyCheckAndSearch() {
    ItemId id = overdue();

    upkeep.retire(items.author(), id);
    runTheNight();

    assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(ItemStatus.ARCHIVED);
    assertThat(reminders(id)).isZero();
  }
}
