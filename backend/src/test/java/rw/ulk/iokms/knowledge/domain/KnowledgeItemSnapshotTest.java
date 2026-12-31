package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** Storing and rebuilding an item (Memento), and rejecting stored data the domain cannot make. */
class KnowledgeItemSnapshotTest {

  private static final KnowledgeVersion V1 = KnowledgeVersion.of(1, "v1", Map.of());
  private static final KnowledgeVersion V2 = KnowledgeVersion.of(2, "v2", Map.of());

  private static KnowledgeItem publishedThenEdited() {
    KnowledgeItem item =
        KnowledgeItem.create(KnowledgeTypeId.newId(), new UserId("owner"), "Title", "v1", Map.of());
    item.submit();
    item.approve();
    item.edit("v2", Map.of());
    return item;
  }

  private static KnowledgeItem.Snapshot snapshot(
      ItemStatus status, int published, List<KnowledgeVersion> versions) {
    return new KnowledgeItem.Snapshot(
        ItemId.newId(),
        KnowledgeTypeId.newId(),
        new UserId("owner"),
        "Title",
        status,
        published,
        versions,
        7);
  }

  @Test
  void aRestoredItemEqualsTheOriginalInEveryPart() {
    KnowledgeItem original = publishedThenEdited();

    KnowledgeItem restored = KnowledgeItem.restore(original.snapshot());

    assertThat(restored.snapshot()).isEqualTo(original.snapshot());
    assertThat(restored.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(restored.publishedVersion()).map(KnowledgeVersion::content).contains("v1");
    assertThat(restored.draftVersion()).map(KnowledgeVersion::content).contains("v2");
  }

  @Test
  void aRestoredItemKeepsFollowingTheLifecycle() {
    KnowledgeItem restored = KnowledgeItem.restore(publishedThenEdited().snapshot());

    restored.submit();
    restored.approve();

    assertThat(restored.publishedVersion()).map(KnowledgeVersion::number).contains(2);
  }

  @Test
  void aNewItemHasRevisionZeroAndARestoredOneKeepsItsRevision() {
    assertThat(publishedThenEdited().revision()).isZero();
    assertThat(KnowledgeItem.restore(snapshot(ItemStatus.DRAFT, 0, List.of(V1))).revision())
        .isEqualTo(7);
  }

  @Test
  void theSnapshotKeepsACopyOfTheVersions() {
    List<KnowledgeVersion> versions = new ArrayList<>(List.of(V1));
    KnowledgeItem.Snapshot snapshot = snapshot(ItemStatus.DRAFT, 0, versions);

    versions.add(V2);

    assertThat(snapshot.versions()).containsExactly(V1);
  }

  @Test
  void rejectsAnItemWithoutVersions() {
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(ItemStatus.DRAFT, 0, List.of())))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("an item needs at least one version");
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(ItemStatus.DRAFT, 0, null)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsVersionsWithAGapOrNotStartingAtOne() {
    KnowledgeVersion v3 = KnowledgeVersion.of(3, "v3", Map.of());

    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(ItemStatus.DRAFT, 0, List.of(V1, v3))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("versions must be numbered 1 to n without gaps");
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(ItemStatus.DRAFT, 0, List.of(V2))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsAPublishedNumberOutOfRange() {
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(ItemStatus.PUBLISHED, 2, List.of(V1))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("publishedNumber out of range: 2");
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(ItemStatus.DRAFT, -1, List.of(V1))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void acceptsAPublishedNumberEqualToTheLastVersion() {
    KnowledgeItem item = KnowledgeItem.restore(snapshot(ItemStatus.PUBLISHED, 2, List.of(V1, V2)));

    assertThat(item.publishedVersion()).contains(V2);
  }

  @ParameterizedTest
  @EnumSource(
      value = ItemStatus.class,
      names = {"PUBLISHED", "DUE_FOR_REVIEW", "ARCHIVED"})
  void rejectsAnApprovedStatusWithoutAPublishedVersion(ItemStatus status) {
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(status, 0, List.of(V1))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(status + " needs a published version");
  }

  @ParameterizedTest
  @EnumSource(
      value = ItemStatus.class,
      names = {"DRAFT", "IN_REVIEW"})
  void acceptsANeverApprovedItem(ItemStatus status) {
    assertThat(KnowledgeItem.restore(snapshot(status, 0, List.of(V1))).status()).isEqualTo(status);
  }

  @Test
  void rejectsAMissingSnapshotOrStatus() {
    assertThatThrownBy(() -> KnowledgeItem.restore(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> KnowledgeItem.restore(snapshot(null, 0, List.of(V1))))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void staleItemExceptionNamesTheLoadedRevision() {
    ItemId id = ItemId.newId();

    assertThat(new StaleItemException(id, 3))
        .hasMessage(
            "Item " + id.value() + " was changed by someone else after revision 3 was loaded");
  }
}
