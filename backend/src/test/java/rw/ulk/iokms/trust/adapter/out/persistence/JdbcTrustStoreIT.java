package rw.ulk.iokms.trust.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.trust.application.TrustFacts;

/** The trust facts read from the real tables, and the stored score. */
@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class JdbcTrustStoreIT {

  @Autowired private JdbcTrustStore store;
  @Autowired private PublishedItems items;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void department() {
    items.freshDepartment();
  }

  private void requireFields(ItemId item) {
    jdbc.update(
        """
        UPDATE knowledge_type SET field_schema = '[
          {"key": "system", "type": "TEXT", "label": "System", "choices": [], "required": true},
          {"key": "hours", "type": "NUMBER", "label": "Hours", "choices": [], "required": true},
          {"key": "tier", "type": "TEXT", "label": "Tier", "choices": [], "required": false}]'
        WHERE id = (SELECT type_id FROM knowledge_item WHERE id = ?)
        """,
        item.value());
  }

  @Test
  void aPublishedItemsFactsComeFromItsLiveVersionAndItsApproval() {
    Instant before = Instant.now().minus(Duration.ofMinutes(1));
    ItemId item = items.published("Text.");
    requireFields(item);
    jdbc.update(
        "UPDATE knowledge_version SET fields = '{\"system\": \"Core DB\", \"hours\": \" \"}'"
            + " WHERE item_id = ?",
        item.value());

    TrustFacts facts = store.facts(item).orElseThrow();

    assertThat(facts.status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(facts.reviewCycleDays()).isEqualTo(90);
    assertThat(facts.confirmedAt()).hasValueSatisfying(at -> assertThat(at).isAfter(before));
    assertThat(facts.ownerInItemDepartment()).isTrue();
    assertThat(facts.ownerIsApprover()).isFalse();
    assertThat(facts.requiredFieldsTotal()).isEqualTo(2);
    assertThat(facts.requiredFieldsFilled()).isEqualTo(1);
  }

  @Test
  void aDraftWasNeverConfirmedAndAnOwnerWhoApprovesCountsAsApprover() {
    ItemId draft = items.draft("Text.");
    ItemId other = items.published("Other.");
    String owner =
        jdbc.queryForObject(
            "SELECT owner_id FROM knowledge_item WHERE id = ?", String.class, draft.value());
    jdbc.update(
        "UPDATE review SET reviewer_id = ? WHERE version_id IN"
            + " (SELECT id FROM knowledge_version WHERE item_id = ?)",
        owner,
        other.value());

    TrustFacts facts = store.facts(draft).orElseThrow();

    assertThat(facts.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(facts.confirmedAt()).isEmpty();
    assertThat(facts.ownerIsApprover()).isTrue();
    assertThat(store.facts(new ItemId(UUID.randomUUID()))).isEmpty();
  }

  @Test
  void aSavedScoreTakesTheItemOutOfTheUnscoredList() {
    ItemId published = items.published("Text.");
    ItemId draft = items.draft("Text.");

    assertThat(store.unscoredPublished()).contains(published).doesNotContain(draft);
    store.save(published, 0.81);

    assertThat(store.unscoredPublished()).doesNotContain(published);
    assertThat(
            jdbc.queryForObject(
                "SELECT trust_score FROM knowledge_item WHERE id = ?",
                Double.class,
                published.value()))
        .isEqualTo(0.81);
  }
}
