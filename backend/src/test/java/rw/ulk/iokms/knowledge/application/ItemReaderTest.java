package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.ALICE;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.BOB;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.CAROL;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.DAN;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.runbookInput;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.shared.domain.NotFound;

class ItemReaderTest {

  private final KnowledgeWorld world = new KnowledgeWorld();

  @Test
  void theOwnerSeesTheirDraft() {
    ItemId id = world.aliceDraft();

    ItemDetail detail = world.reader.get(ALICE, id);

    assertThat(detail.summary().title()).isEqualTo("Core database recovery");
    assertThat(detail.revision()).isEqualTo(1);
    assertThat(detail.published()).isEmpty();
    assertThat(detail.draft()).map(KnowledgeVersion::number).contains(1);
  }

  @Test
  void othersCannotSeeAnItemThatWasNeverPublished() {
    ItemId id = world.aliceDraft();

    assertThatThrownBy(() -> world.reader.get(BOB, id))
        .isInstanceOf(NotFound.class)
        .hasMessage("Item " + id.value() + " was not found");
  }

  @Test
  void othersSeeThePublishedVersionButNeverTheNewDraft() {
    ItemId id = world.alicePublished();
    world.commands.update(ALICE, id, runbookInput("Core database recovery", "9"), 2);

    ItemDetail forBob = world.reader.get(BOB, id);
    ItemDetail forAlice = world.reader.get(ALICE, id);

    assertThat(forBob.published()).map(KnowledgeVersion::number).contains(1);
    assertThat(forBob.draft()).isEmpty();
    assertThat(forAlice.draft()).map(KnowledgeVersion::number).contains(2);
  }

  @Test
  void anArchivedItemIsHiddenFromOthersButNotFromItsOwner() {
    ItemId id = world.alicePublished();
    KnowledgeItem item = world.stored(id);
    item.retire();
    world.items.save(item);

    assertThatThrownBy(() -> world.reader.get(BOB, id)).isInstanceOf(NotFound.class);
    assertThat(world.reader.get(ALICE, id).summary().status()).isEqualTo(ItemStatus.ARCHIVED);
  }

  @Test
  void thePolicyDecidesForOthers() {
    ItemId confidential =
        world.commands.create(
            ALICE,
            world.runbook.id(),
            new ItemInput(
                "Secret runbook",
                "",
                Map.of("hours", "1"),
                new ItemInput.PolicyInput(
                    Visibility.DEPARTMENT, Classification.CONFIDENTIAL, Set.of())));
    KnowledgeItem item = world.stored(confidential);
    item.submit();
    item.approve();
    world.items.save(item);

    assertThat(world.reader.get(BOB, confidential).published()).isPresent();
    assertThatThrownBy(() -> world.reader.get(DAN, confidential))
        .as("IT, but clearance too low")
        .isInstanceOf(NotFound.class);
    assertThatThrownBy(() -> world.reader.get(CAROL, confidential))
        .as("other department")
        .isInstanceOf(NotFound.class);
  }

  @Test
  void aReviewerReadsTheDraftOfAnItemWaitingForReview() {
    ItemId id = world.aliceSubmitted();

    ItemDetail detail = world.reader.get(BOB, id);

    assertThat(detail.published()).isEmpty();
    assertThat(detail.draft()).map(KnowledgeVersion::number).contains(1);
  }

  @Test
  void aColleagueWithoutTheReviewerRoleDoesNotSeeAnItemInReview() {
    ItemId id = world.aliceSubmitted();

    assertThatThrownBy(() -> world.reader.get(DAN, id)).isInstanceOf(NotFound.class);
  }

  @Test
  void afterASendBackTheReviewerStillSeesTheItemButNoLongerItsDraft() {
    ItemId id = world.aliceSubmitted();
    world.reviews.sendBack(BOB, id, "Needs work");

    ItemDetail detail = world.reader.reviewed(BOB, id);

    assertThat(detail.summary().status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(detail.draft()).isEmpty();
    assertThatThrownBy(() -> world.reader.get(BOB, id)).isInstanceOf(NotFound.class);
  }

  @Test
  void theReviewQueueIsForReviewersOnly() {
    world.reader.awaitingReview(BOB, new Paging(0, 20));

    assertThat(world.queries.calls).containsExactly("review kc-bob Paging[page=0, size=20]");
    assertThatThrownBy(() -> world.reader.awaitingReview(ALICE, new Paging(0, 20)))
        .isInstanceOf(rw.ulk.iokms.shared.domain.Forbidden.class);
  }

  @Test
  void anUnknownItemIsNotFound() {
    assertThatThrownBy(() -> world.reader.get(ALICE, ItemId.newId())).isInstanceOf(NotFound.class);
  }

  @Test
  void listsAreAskedForTheSignedInViewer() {
    world.reader.list(BOB, Optional.of(ItemStatus.PUBLISHED), new Paging(2, 10));

    assertThat(world.queries.calls)
        .containsExactly("visible kc-bob Optional[PUBLISHED] Paging[page=2, size=10]");
  }
}
