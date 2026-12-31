package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.ALICE;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.BOB;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.DAN;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.ERIN;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.FRANK;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.NOW;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.runbookInput;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.IllegalTransition;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.knowledge.domain.Review;
import rw.ulk.iokms.knowledge.domain.ReviewDecision;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;

class ReviewCommandsTest {

  private final KnowledgeWorld world = new KnowledgeWorld();

  @Test
  void approvingPublishesTheVersionUnderReview() {
    ItemId id = world.aliceSubmitted();

    world.reviews.approve(BOB, id);

    KnowledgeItem item = world.stored(id);
    assertThat(item.status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(item.publishedVersion()).map(KnowledgeVersion::number).contains(1);
  }

  @Test
  void anApprovalIsKeptInTheReviewHistoryAndTheAuditLog() {
    ItemId id = world.aliceSubmitted();

    world.reviews.approve(BOB, id);

    assertThat(world.reviewLog.decisions)
        .containsExactly(new Review(id, 1, BOB.id(), ReviewDecision.APPROVED, "", NOW));
    assertThat(world.auditActions())
        .containsExactly("ITEM_CREATED", "ITEM_SUBMITTED", "ITEM_APPROVED");
    assertThat(world.auditLog.last().orElseThrow().entry().actor()).isEqualTo(BOB.id());
  }

  @Test
  void anApprovalSetsTheNextReviewFromTheTypesCycle() {
    ItemId id = world.aliceSubmitted();

    world.reviews.approve(BOB, id);

    assertThat(world.reviewLog.dueDates).containsEntry(id, NOW.plus(Duration.ofDays(90)));
  }

  @Test
  void anApprovalLeavesAnIndexJobForThatVersionAndATrustJobInTheOutbox() {
    ItemId id = world.aliceSubmitted();

    world.reviews.approve(BOB, id);

    assertThat(world.outbox)
        .extracting(Job::type)
        .containsExactly(JobType.ITEM_PUBLISHED, JobType.TRUST_REFRESH);
    assertThat(world.outbox)
        .allSatisfy(job -> {
          assertThat(job.subjectId()).isEqualTo(id.value());
          assertThat(job.attempt()).isEqualTo(1);
        });
    assertThat(world.outbox.get(0).payload()).containsExactly(Map.entry("version", "1"));
    assertThat(world.outbox.get(1).payload()).isEmpty();
  }

  @Test
  void approvingANewVersionRecordsThatVersion() {
    ItemId id = world.alicePublished();
    world.commands.update(ALICE, id, runbookInput("Core database recovery", "2"), 2);
    world.commands.submit(ALICE, id);

    world.reviews.approve(BOB, id);

    assertThat(world.reviewLog.decisions).extracting(Review::versionNumber).containsExactly(2);
    assertThat(world.outbox)
        .filteredOn(job -> job.type() == JobType.ITEM_PUBLISHED)
        .extracting(job -> job.payload().get("version"))
        .containsExactly("2");
    assertThat(world.stored(id).publishedVersion()).map(KnowledgeVersion::number).contains(2);
  }

  @Test
  void sendingBackReturnsTheDraftToItsOwnerWithTheComment() {
    ItemId id = world.aliceSubmitted();

    world.reviews.sendBack(BOB, id, "  Add the restore command  ");

    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(world.reviewLog.decisions)
        .containsExactly(
            new Review(id, 1, BOB.id(), ReviewDecision.SENT_BACK, "Add the restore command", NOW));
    assertThat(world.reviewLog.dueDates).isEmpty();
    assertThat(world.auditActions()).endsWith("ITEM_SENT_BACK");
    assertThat(world.outbox).isEmpty();
  }

  @Test
  void onlyReviewersDecide() {
    ItemId id = world.aliceSubmitted();

    assertThatThrownBy(() -> world.reviews.approve(DAN, id)).isInstanceOf(Forbidden.class);
    assertThatThrownBy(() -> world.reviews.sendBack(DAN, id, "")).isInstanceOf(Forbidden.class);
    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.IN_REVIEW);
    assertThat(world.outbox).isEmpty();
  }

  @Test
  void nobodyReviewsTheirOwnItem() {
    ItemId id = world.commands.create(ERIN, world.runbook.id(), runbookInput("Erin's", "3"));
    world.commands.submit(ERIN, id);

    assertThatThrownBy(() -> world.reviews.approve(ERIN, id))
        .isInstanceOf(Forbidden.class)
        .hasMessage("Nobody can review their own item");
  }

  @Test
  void aReviewerThePolicyKeepsOutGetsNotFound() {
    ItemId id =
        world.commands.create(
            ALICE,
            world.runbook.id(),
            new ItemInput(
                "IT only",
                "",
                Map.of("hours", "1"),
                new ItemInput.PolicyInput(
                    Visibility.DEPARTMENT, Classification.INTERNAL, Set.of())));
    world.commands.submit(ALICE, id);

    assertThatThrownBy(() -> world.reviews.approve(FRANK, id)).isInstanceOf(NotFound.class);
  }

  @Test
  void onlyAnItemInReviewCanBeDecidedAndNothingIsRecordedOtherwise() {
    ItemId draft = world.aliceDraft();

    assertThatThrownBy(() -> world.reviews.approve(BOB, draft))
        .isInstanceOf(IllegalTransition.class);
    assertThatThrownBy(() -> world.reviews.sendBack(BOB, draft, "x"))
        .isInstanceOf(IllegalTransition.class);
    assertThat(world.reviewLog.decisions).isEmpty();
    assertThat(world.auditActions()).containsExactly("ITEM_CREATED");
    assertThat(world.outbox).isEmpty();
  }
}
