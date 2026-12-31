package rw.ulk.iokms.knowledge.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static rw.ulk.iokms.knowledge.adapter.out.persistence.ItemFixtures.everyone;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.knowledge.application.ItemPage;
import rw.ulk.iokms.knowledge.application.ItemQueries;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;

/** The visibility rules of item lists, beyond the access policy itself. */
@IntegrationTest
@Transactional
@Import(ItemFixtures.class)
class JdbcItemQueriesIT {

  @Autowired private ItemFixtures fixtures;
  @Autowired private ItemQueries queries;

  private DepartmentId it;
  private KnowledgeType type;
  private UserId alice;
  private UserId bob;

  @BeforeEach
  void world() {
    it = fixtures.department();
    type = fixtures.type(it);
    alice = fixtures.user(it, Classification.INTERNAL, "Alice Uwase");
    bob = fixtures.user(it, Classification.INTERNAL, "Bob Mugisha");
  }

  private Viewer viewer(UserId id) {
    return new Viewer(id, Optional.of(it), Set.of(), Classification.INTERNAL);
  }

  /** Only rows of this test's type, so data committed by other tests does not interfere. */
  private List<String> ids(ItemPage page) {
    return page.items().stream()
        .filter(row -> row.typeId().equals(type.id().value().toString()))
        .map(ItemSummary::id)
        .toList();
  }

  private static String text(ItemId id) {
    return id.value().toString();
  }

  private List<String> visible(UserId who) {
    return ids(queries.visibleTo(viewer(who), Optional.empty(), new Paging(0, 100)));
  }

  @Test
  void theOwnerSeesTheirDraftOthersDoNot() {
    ItemId draft = fixtures.draft(type, alice, everyone(it));

    assertThat(visible(alice)).containsExactly(text(draft));
    assertThat(visible(bob)).isEmpty();
  }

  @Test
  void othersSeePublishedItemsButNotArchivedOnes() {
    ItemId published = fixtures.published(type, alice, everyone(it));
    ItemId archived = fixtures.published(type, alice, everyone(it));
    fixtures.retire(archived);

    assertThat(visible(bob)).containsExactly(text(published));
    assertThat(visible(alice)).containsExactlyInAnyOrder(text(published), text(archived));
  }

  @Test
  void aRowCarriesTheNamesAndStatusAList() {
    ItemId id = fixtures.published(type, alice, everyone(it));

    ItemSummary row = queries.summary(id).orElseThrow();

    assertThat(row.title()).isEqualTo("Draft");
    assertThat(row.typeName()).isEqualTo(type.name());
    assertThat(row.ownerId()).isEqualTo(alice.value());
    assertThat(row.ownerName()).isEqualTo("Alice Uwase");
    assertThat(row.status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(row.updatedAt()).isNotNull();
    assertThat(queries.summary(ItemId.newId())).isEmpty();
  }

  @Test
  void theStatusFilterKeepsOnlyThatState() {
    ItemId draft = fixtures.draft(type, alice, everyone(it));
    fixtures.published(type, alice, everyone(it));

    List<String> drafts =
        ids(queries.visibleTo(viewer(alice), Optional.of(ItemStatus.DRAFT), new Paging(0, 100)));

    assertThat(drafts).containsExactly(text(draft));
  }

  @Test
  void pagesAreNewestFirstAndCarryTheTotal() {
    ItemId first = fixtures.draft(type, alice, everyone(it));
    ItemId second = fixtures.draft(type, alice, everyone(it));
    ItemId third = fixtures.draft(type, alice, everyone(it));
    Viewer owner = viewer(alice);

    ItemPage page = queries.visibleTo(owner, Optional.empty(), new Paging(0, 2));
    ItemPage next = queries.visibleTo(owner, Optional.empty(), new Paging(1, 2));

    assertThat(ids(page)).containsExactly(text(third), text(second));
    assertThat(ids(next)).containsExactly(text(first));
    assertThat(page.total()).isEqualTo(3);
  }

  @Test
  void theReviewQueueHoldsOtherPeoplesSubmittedItemsOnly() {
    ItemId alicesSubmitted = fixtures.submitted(type, alice, everyone(it));
    fixtures.submitted(type, bob, everyone(it));
    fixtures.draft(type, alice, everyone(it));

    assertThat(ids(queries.awaitingReview(viewer(bob), new Paging(0, 100))))
        .containsExactly(text(alicesSubmitted));
  }
}
