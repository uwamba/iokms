package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.ALICE;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.BOB;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.CAROL;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.DAN;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.IT;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.everyone;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.runbookInput;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.audit.domain.ChainVerifier;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.IllegalTransition;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.knowledge.domain.StaleItemException;
import rw.ulk.iokms.shared.domain.DomainException.Detail;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

class ItemCommandsTest {

  private final KnowledgeWorld world = new KnowledgeWorld();

  // --- create

  @Test
  void anAuthorCreatesADraftWithVersionOneAndItsPolicy() {
    ItemId id = world.aliceDraft();

    KnowledgeItem item = world.stored(id);
    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(item.ownerId()).isEqualTo(ALICE.id());
    assertThat(item.title()).isEqualTo("Core database recovery");
    assertThat(item.draftVersion())
        .map(KnowledgeVersion::fieldValues)
        .contains(Map.of("hours", "4"));
    assertThat(world.policies.find(id))
        .contains(AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, IT));
  }

  @Test
  void creatingIsAuditedInAnIntactChainWithTheAuthorAndItem() {
    ItemId id = world.aliceDraft();

    assertThat(world.auditActions()).containsExactly("ITEM_CREATED");
    assertThat(world.auditLog.events.get(0).entry().actor()).isEqualTo(ALICE.id());
    assertThat(world.auditLog.events.get(0).entry().subject()).isEqualTo("item:" + id.value());
    assertThat(new ChainVerifier().verify(world.auditLog.allInOrder()).isIntact()).isTrue();
  }

  @Test
  void onlyAuthorsCreate() {
    assertThatThrownBy(
            () -> world.commands.create(DAN, world.runbook.id(), runbookInput("Title", "4")))
        .isInstanceOf(Forbidden.class);
    assertThat(world.items.rows).isEmpty();
  }

  @Test
  void anAuthorUsesOnlyTheirOwnDepartmentsTypes() {
    assertThatThrownBy(
            () -> world.commands.create(CAROL, world.runbook.id(), runbookInput("Title", "4")))
        .isInstanceOf(Forbidden.class)
        .hasMessageContaining("own department");
  }

  @Test
  void anUnknownTypeIsAFieldError() {
    assertThatThrownBy(
            () -> world.commands.create(ALICE, KnowledgeTypeId.newId(), runbookInput("T", "4")))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.details())
                    .containsExactly(new Detail("typeId", "is not a known type")));
  }

  @Test
  void everyProblemIsReportedAtOnce() {
    ItemInput input = new ItemInput(" ", "body", Map.of("hours", "four"), null);

    assertThatThrownBy(() -> world.commands.create(ALICE, world.runbook.id(), input))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.details())
                    .extracting(Detail::field)
                    .containsExactly("title", "hours", "policy"));
    assertThat(world.items.rows).isEmpty();
  }

  @Test
  void aPolicyMissingItsClassificationOrGroupsIsAFieldError() {
    ItemInput noClassification =
        new ItemInput(
            "T",
            "",
            Map.of("hours", "1"),
            new ItemInput.PolicyInput(Visibility.GROUPS, null, null));
    ItemInput noGroups =
        new ItemInput(
            "T",
            "",
            Map.of("hours", "1"),
            new ItemInput.PolicyInput(Visibility.GROUPS, Classification.INTERNAL, Set.of()));

    assertThatThrownBy(() -> world.commands.create(ALICE, world.runbook.id(), noClassification))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.details())
                    .containsExactly(
                        new Detail("policy", "needs a visibility and a classification")));
    assertThatThrownBy(() -> world.commands.create(ALICE, world.runbook.id(), noGroups))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.details())
                    .containsExactly(
                        new Detail(
                            "policy", "GROUPS visibility needs at least one allowed group")));
  }

  // --- update

  @Test
  void updatingADraftReplacesItAndRetitles() {
    ItemId id = world.aliceDraft();

    world.commands.update(ALICE, id, runbookInput("Core DB recovery", "6"), 1);

    KnowledgeItem item = world.stored(id);
    assertThat(item.title()).isEqualTo("Core DB recovery");
    assertThat(item.versions()).hasSize(1);
    assertThat(item.draftVersion())
        .map(KnowledgeVersion::fieldValues)
        .contains(Map.of("hours", "6"));
    assertThat(world.auditActions()).containsExactly("ITEM_CREATED", "ITEM_UPDATED");
  }

  @Test
  void updatingAPublishedItemStartsANewDraftWhileThePublishedOneStaysLive() {
    ItemId id = world.alicePublished();

    world.commands.update(ALICE, id, runbookInput("Core database recovery", "2"), 2);

    KnowledgeItem item = world.stored(id);
    assertThat(item.status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(item.publishedVersion()).map(KnowledgeVersion::number).contains(1);
    assertThat(item.draftVersion()).map(KnowledgeVersion::number).contains(2);
  }

  @Test
  void narrowingThePolicyOfAPublishedItemQueuesAChunkAccessUpdate() {
    ItemId id = world.alicePublished();
    ItemInput narrower =
        new ItemInput(
            "Core database recovery",
            "Restore from backup",
            Map.of("hours", "4"),
            new ItemInput.PolicyInput(Visibility.DEPARTMENT, Classification.INTERNAL, Set.of()));

    world.commands.update(ALICE, id, narrower, 2);

    assertThat(world.outbox)
        .singleElement()
        .satisfies(job -> {
          assertThat(job.type()).isEqualTo(JobType.ITEM_ACCESS_CHANGED);
          assertThat(job.subjectId()).isEqualTo(id.value());
        });
  }

  @Test
  void keepingThePolicyOfAPublishedItemQueuesNothing() {
    ItemId id = world.alicePublished();

    world.commands.update(ALICE, id, runbookInput("Core database recovery", "2"), 2);

    assertThat(world.outbox).isEmpty();
  }

  @Test
  void aDraftsPolicyChangeIsCopiedToItsFileChunksToo() {
    ItemId id = world.aliceDraft();
    ItemInput narrower =
        new ItemInput(
            "Core database recovery",
            "",
            Map.of("hours", "4"),
            new ItemInput.PolicyInput(Visibility.DEPARTMENT, Classification.INTERNAL, Set.of()));

    world.commands.update(ALICE, id, narrower, 1);

    assertThat(world.outbox)
        .singleElement()
        .satisfies(job -> assertThat(job.type()).isEqualTo(JobType.ITEM_ACCESS_CHANGED));
  }

  @Test
  void aChangeMadeOnAnOldRevisionIsRefused() {
    ItemId id = world.aliceDraft();
    world.commands.update(ALICE, id, runbookInput("Second", "5"), 1);

    assertThatThrownBy(() -> world.commands.update(ALICE, id, runbookInput("Third", "6"), 1))
        .isInstanceOf(StaleItemException.class);
    assertThat(world.stored(id).title()).isEqualTo("Second");
  }

  @Test
  void anItemInReviewCannotBeChanged() {
    ItemId id = world.aliceDraft();
    world.commands.submit(ALICE, id);

    assertThatThrownBy(() -> world.commands.update(ALICE, id, runbookInput("T", "1"), 2))
        .isInstanceOf(IllegalTransition.class);
  }

  @Test
  void someoneWhoMaySeeButDoesNotOwnTheItemIsForbidden() {
    ItemId id = world.alicePublished();

    assertThatThrownBy(() -> world.commands.update(BOB, id, runbookInput("Mine now", "1"), 2))
        .isInstanceOf(Forbidden.class);
  }

  @Test
  void someoneWhoMayNotSeeTheItemGetsNotFound() {
    ItemId id = world.aliceDraft();

    assertThatThrownBy(() -> world.commands.update(BOB, id, runbookInput("T", "1"), 1))
        .isInstanceOf(NotFound.class);
    assertThatThrownBy(() -> world.commands.submit(BOB, id)).isInstanceOf(NotFound.class);
  }

  @Test
  void updateValidatesLikeCreate() {
    ItemId id = world.aliceDraft();

    assertThatThrownBy(
            () -> world.commands.update(ALICE, id, new ItemInput("T", "", Map.of(), everyone()), 1))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e -> assertThat(e.details()).extracting(Detail::field).containsExactly("hours"));
  }

  // --- submit

  @Test
  void submittingSendsTheDraftToReviewOnce() {
    ItemId id = world.aliceDraft();

    world.commands.submit(ALICE, id);

    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.IN_REVIEW);
    assertThat(world.auditActions()).containsExactly("ITEM_CREATED", "ITEM_SUBMITTED");
    assertThatThrownBy(() -> world.commands.submit(ALICE, id))
        .isInstanceOf(IllegalTransition.class);
  }
}
