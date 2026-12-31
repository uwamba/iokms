package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** The version rules of spec D2 §1–2: history is kept, and the published version stays live. */
class KnowledgeItemVersionTest {

  private static final Map<String, String> FIELDS = Map.of("system", "Core insurance database");

  private final KnowledgeItem item =
      KnowledgeItem.create(
          KnowledgeTypeId.newId(), new UserId("infra.lead"), "DB recovery", "v1 body", FIELDS);

  private void publish() {
    item.submit();
    item.approve();
  }

  @Test
  void createMakesDraftVersionOneAndNothingPublished() {
    assertThat(item.versions()).hasSize(1);
    assertThat(item.draftVersion())
        .hasValueSatisfying(v -> {
          assertThat(v.number()).isEqualTo(1);
          assertThat(v.content()).isEqualTo("v1 body");
          assertThat(v.fieldValues()).isEqualTo(FIELDS);
        });
    assertThat(item.publishedVersion()).isEmpty();
  }

  @Test
  void approvePublishesTheDraftAndClearsIt() {
    publish();

    assertThat(item.publishedVersion()).map(KnowledgeVersion::number).contains(1);
    assertThat(item.draftVersion()).isEmpty();
  }

  @Test
  void editAddsADraftWhileThePublishedVersionStaysLive() {
    publish();
    KnowledgeVersion live = item.publishedVersion().orElseThrow();

    item.edit("v2 body", Map.of("system", "Core DB"));

    assertThat(item.publishedVersion()).contains(live);
    assertThat(item.draftVersion())
        .hasValueSatisfying(v -> {
          assertThat(v.number()).isEqualTo(2);
          assertThat(v.content()).isEqualTo("v2 body");
        });
    assertThat(item.versions()).extracting(KnowledgeVersion::number).containsExactly(1, 2);
  }

  @Test
  void approvingTheNewDraftReplacesThePublishedVersionAndKeepsHistory() {
    publish();
    item.edit("v2 body", FIELDS);
    publish();

    assertThat(item.publishedVersion()).map(KnowledgeVersion::content).contains("v2 body");
    assertThat(item.draftVersion()).isEmpty();
    assertThat(item.versions())
        .extracting(KnowledgeVersion::content)
        .containsExactly("v1 body", "v2 body");
  }

  @Test
  void updateDraftReplacesTheDraftAndKeepsItsNumber() {
    publish();
    item.edit("v2 first try", FIELDS);

    item.updateDraft("v2 final", FIELDS);

    assertThat(item.versions())
        .extracting(KnowledgeVersion::content)
        .containsExactly("v1 body", "v2 final");
    assertThat(item.draftVersion()).map(KnowledgeVersion::number).contains(2);
    assertThat(item.publishedVersion()).map(KnowledgeVersion::content).contains("v1 body");
  }

  @Test
  void updateDraftIsRefusedOutsideTheDraftStateAndChangesNothing() {
    item.submit();

    assertThatThrownBy(() -> item.updateDraft("sneaky change", FIELDS))
        .isInstanceOf(IllegalTransition.class);
    assertThat(item.versions()).extracting(KnowledgeVersion::content).containsExactly("v1 body");
  }

  @Test
  void refusedEditAddsNoVersion() {
    assertThatThrownBy(() -> item.edit("v2", FIELDS)).isInstanceOf(IllegalTransition.class);

    assertThat(item.versions()).hasSize(1);
  }

  @Test
  void invalidContentLeavesStateAndVersionsUnchanged() {
    publish();

    assertThatThrownBy(() -> item.edit(null, FIELDS)).isInstanceOf(NullPointerException.class);

    assertThat(item.status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(item.versions()).hasSize(1);
  }

  @Test
  void versionsCannotBeChangedFromOutside() {
    assertThatThrownBy(() -> item.versions().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
