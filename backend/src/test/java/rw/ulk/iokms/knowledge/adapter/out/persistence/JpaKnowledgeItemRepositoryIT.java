package rw.ulk.iokms.knowledge.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.knowledge.domain.StaleItemException;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

@IntegrationTest
@Transactional
class JpaKnowledgeItemRepositoryIT {

  @Autowired private KnowledgeItemRepository items;
  @Autowired private KnowledgeTypeRepository types;
  @Autowired private JdbcTemplate jdbc;

  private KnowledgeType type;
  private UserId owner;

  @BeforeEach
  void createTypeAndOwner() {
    UUID department = TestData.department(jdbc);
    type = types.save(KnowledgeType.create(new DepartmentId(department), "Policy", 365, List.of()));
    owner = new UserId(TestData.user(jdbc, department));
  }

  private KnowledgeItem newItem() {
    return KnowledgeItem.create(type.id(), owner, "Leave policy", "v1 body", Map.of("a", "1"));
  }

  @Test
  void aNewItemIsStoredWithRevisionOneAndReadBackUnchanged() {
    KnowledgeItem saved = items.save(newItem());

    assertThat(saved.revision()).isEqualTo(1);
    assertThat(items.findById(saved.id()).orElseThrow().snapshot()).isEqualTo(saved.snapshot());
  }

  @Test
  void versionsStateAndThePublishedVersionSurviveTheRoundTrip() {
    KnowledgeItem item = items.save(newItem());
    item.submit();
    item.approve();
    item.edit("v2 body", Map.of("a", "2"));

    KnowledgeItem saved = items.save(item);
    KnowledgeItem loaded = items.findById(item.id()).orElseThrow();

    assertThat(saved.revision()).isEqualTo(2);
    assertThat(loaded.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(loaded.publishedVersion()).map(KnowledgeVersion::content).contains("v1 body");
    assertThat(loaded.draftVersion()).map(KnowledgeVersion::content).contains("v2 body");
    assertThat(loaded.versions())
        .extracting(KnowledgeVersion::contentHash)
        .containsExactlyElementsOf(
            item.versions().stream().map(KnowledgeVersion::contentHash).toList());
  }

  @Test
  void anUpdatedDraftReplacesTheStoredDraft() {
    KnowledgeItem item = items.save(newItem());
    item.updateDraft("better body", Map.of());

    items.save(item);

    assertThat(items.findById(item.id()).orElseThrow().versions())
        .extracting(KnowledgeVersion::content)
        .containsExactly("better body");
  }

  @Test
  void aStaleCopyIsRefusedAndTheNewerChangeIsKept() {
    KnowledgeItem first = items.save(newItem());
    KnowledgeItem copyA = items.findById(first.id()).orElseThrow();
    KnowledgeItem copyB = items.findById(first.id()).orElseThrow();
    copyA.submit();
    items.save(copyA);
    copyB.updateDraft("overwrites A?", Map.of());

    assertThatThrownBy(() -> items.save(copyB)).isInstanceOf(StaleItemException.class);
    assertThat(items.findById(first.id()).orElseThrow().status()).isEqualTo(ItemStatus.IN_REVIEW);
  }

  @Test
  void savingTheSameNewItemTwiceIsRefused() {
    KnowledgeItem item = newItem();
    items.save(item);

    assertThatThrownBy(() -> items.save(item)).isInstanceOf(StaleItemException.class);
  }

  @Test
  void anUnknownIdFindsNothing() {
    assertThat(items.findById(ItemId.newId())).isEmpty();
  }
}
