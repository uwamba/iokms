package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** Identity and lifecycle of an item. Versions are tested in {@link KnowledgeItemVersionTest}. */
class KnowledgeItemTest {

  private static final KnowledgeTypeId POLICY = KnowledgeTypeId.newId();
  private static final UserId OWNER = new UserId("hr.officer");

  private static KnowledgeItem item(String title) {
    return KnowledgeItem.create(POLICY, OWNER, title, "Body", Map.of());
  }

  @Test
  void newItemStartsAsDraftWithItsTypeOwnerAndTrimmedTitle() {
    KnowledgeItem item = item("  Core database recovery  ");

    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(item.id()).isNotNull();
    assertThat(item.typeId()).isEqualTo(POLICY);
    assertThat(item.ownerId()).isEqualTo(OWNER);
    assertThat(item.title()).isEqualTo("Core database recovery");
  }

  @Test
  void followsTheWholeLifecycleFromDraftToArchived() {
    KnowledgeItem item = item("Leave policy");

    item.updateDraft("Better body", Map.of());
    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    item.submit();
    assertThat(item.status()).isEqualTo(ItemStatus.IN_REVIEW);
    item.sendBack();
    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    item.submit();
    item.approve();
    assertThat(item.status()).isEqualTo(ItemStatus.PUBLISHED);
    item.edit("Body v2", Map.of());
    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    item.submit();
    item.approve();
    item.markDue();
    assertThat(item.status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    item.confirmValid();
    assertThat(item.status()).isEqualTo(ItemStatus.PUBLISHED);
    item.retire();
    assertThat(item.status()).isEqualTo(ItemStatus.ARCHIVED);
  }

  @Test
  void retitlingTrimsTheNewTitleAndRefusesABlankOne() {
    KnowledgeItem item = item("Leave policy");

    item.retitle("  Annual leave policy ");

    assertThat(item.title()).isEqualTo("Annual leave policy");
    assertThatThrownBy(() -> item.retitle(" ")).isInstanceOf(IllegalArgumentException.class);
    assertThat(item.snapshot().title()).isEqualTo("Annual leave policy");
  }

  @Test
  void refusedActionLeavesTheItemUnchanged() {
    KnowledgeItem item = item("Leave policy");

    assertThatThrownBy(item::approve).isInstanceOf(IllegalTransition.class);
    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(item.publishedVersion()).isEmpty();
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "\t\n"})
  void rejectsABlankTitle(String title) {
    assertThatThrownBy(() -> item(title))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("title must not be blank");
  }

  @Test
  void rejectsAMissingTypeOrOwner() {
    assertThatThrownBy(() -> KnowledgeItem.create(null, OWNER, "T", "", Map.of()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> KnowledgeItem.create(POLICY, null, "T", "", Map.of()))
        .isInstanceOf(NullPointerException.class);
  }
}
