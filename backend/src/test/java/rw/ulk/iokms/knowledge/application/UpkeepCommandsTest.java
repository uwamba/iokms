package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.ALICE;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.BOB;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.CAROL;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.GINA;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.HENRY;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.NOW;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.IllegalTransition;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.Review;
import rw.ulk.iokms.knowledge.domain.ReviewDecision;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;

class UpkeepCommandsTest {

  private final KnowledgeWorld world = new KnowledgeWorld();

  @Test
  void confirmingADueItemPublishesItAgainUntilTheNextReview() {
    ItemId id = world.aliceDue();

    world.upkeep.confirm(ALICE, id);

    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(world.reviewLog.decisions)
        .containsExactly(new Review(id, 1, ALICE.id(), ReviewDecision.CONFIRMED, "", NOW));
    assertThat(world.reviewLog.dueDates)
        .as("the runbook type's 90-day cycle starts again today")
        .containsEntry(id, NOW.plus(Duration.ofDays(90)));
    assertThat(world.outbox)
        .extracting(Job::type, Job::subjectId)
        .containsExactly(tuple(JobType.TRUST_REFRESH, id.value()));
    assertThat(world.auditActions()).endsWith("ITEM_CONFIRMED");
  }

  @Test
  void anAdminWhoMaySeeTheItemCanConfirmIt() {
    ItemId id = world.aliceDue();

    world.upkeep.confirm(GINA, id);

    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(world.reviewLog.decisions.get(0).reviewer()).isEqualTo(GINA.id());
  }

  @Test
  void someoneWhoMaySeeTheItemButNeitherOwnsNorAdministersItIsRefused() {
    ItemId id = world.aliceDue();

    assertThatThrownBy(() -> world.upkeep.confirm(BOB, id))
        .isInstanceOf(Forbidden.class)
        .hasMessage("Only the owner or an admin can confirm or retire this item");
    assertThatThrownBy(() -> world.upkeep.retire(CAROL, id)).isInstanceOf(Forbidden.class);
    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    assertThat(world.outbox).isEmpty();
  }

  @Test
  void anAdminTheItemsPolicyKeepsOutDoesNotLearnItExists() {
    ItemId id = world.aliceDepartmentOnly();

    assertThatThrownBy(() -> world.upkeep.retire(HENRY, id)).isInstanceOf(NotFound.class);
    assertThatThrownBy(() -> world.upkeep.retire(HENRY, new ItemId(UUID.randomUUID())))
        .isInstanceOf(NotFound.class);
    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.PUBLISHED);
  }

  @Test
  void onlyADueItemCanBeConfirmed() {
    ItemId id = world.alicePublished();

    assertThatThrownBy(() -> world.upkeep.confirm(ALICE, id)).isInstanceOf(IllegalTransition.class);
    assertThat(world.reviewLog.decisions).isEmpty();
  }

  @Test
  void aPublishedOrDueItemCanBeRetired() {
    ItemId published = world.alicePublished();
    ItemId due = world.aliceDue();

    world.upkeep.retire(ALICE, published);
    world.upkeep.retire(GINA, due);

    assertThat(world.stored(published).status()).isEqualTo(ItemStatus.ARCHIVED);
    assertThat(world.stored(due).status()).isEqualTo(ItemStatus.ARCHIVED);
    assertThat(world.auditActions()).endsWith("ITEM_RETIRED", "ITEM_RETIRED");
    assertThat(world.outbox).isEmpty();
  }

  @Test
  void aDraftCannotBeRetired() {
    ItemId id = world.aliceDraft();

    assertThatThrownBy(() -> world.upkeep.retire(ALICE, id)).isInstanceOf(IllegalTransition.class);
  }

  @Test
  void theOwnerAndTheAdminStillSeeTheRetiredItem() {
    ItemId id = world.alicePublished();
    world.upkeep.retire(ALICE, id);

    assertThat(world.reader.kept(ALICE, id).policy()).isNotNull();
    assertThat(world.reader.kept(GINA, id).published()).isPresent();
  }
}
