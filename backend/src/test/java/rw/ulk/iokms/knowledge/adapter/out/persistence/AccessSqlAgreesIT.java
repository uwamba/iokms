package rw.ulk.iokms.knowledge.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.AccessPolicyEvaluator;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemQueries;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;

/**
 * Step 4 "Filter query" (SQL) and steps 2–3 ({@link AccessPolicyEvaluator}) must give the same
 * answers: the same 24 cases as {@code AccessPolicyEvaluatorTest}, against a real database, for
 * both lists that filter by access.
 */
@IntegrationTest
@Transactional
@Import(ItemFixtures.class)
class AccessSqlAgreesIT {

  private static final Set<String> ALLOWED_GROUPS = Set.of("auditors", "hr-partners");

  @Autowired private ItemFixtures fixtures;
  @Autowired private ItemQueries queries;

  private final AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();
  private DepartmentId hr;
  private DepartmentId it;
  private KnowledgeType hrType;
  private UserId hrOwner;

  @BeforeEach
  void departments() {
    hr = fixtures.department();
    it = fixtures.department();
    hrType = fixtures.type(hr);
    hrOwner = fixtures.user(hr, Classification.RESTRICTED, "HR owner");
  }

  private AccessPolicy hrPolicy(Visibility visibility, Classification classification) {
    return visibility == Visibility.GROUPS
        ? AccessPolicy.forGroups(classification, hr, ALLOWED_GROUPS)
        : AccessPolicy.of(visibility, classification, hr);
  }

  private Viewer viewer(String who, Classification clearance) {
    DepartmentId dept = who.startsWith("HR") ? hr : it;
    Set<String> groups = who.endsWith("+auditors") ? Set.of("auditors", "staff") : Set.of("staff");
    return new Viewer(new UserId("someone"), Optional.of(dept), groups, clearance);
  }

  private static boolean listed(Iterable<ItemSummary> rows, ItemId id) {
    for (ItemSummary row : rows) {
      if (row.id().equals(id.value().toString())) {
        return true;
      }
    }
    return false;
  }

  @ParameterizedTest(name = "{0} {1} HR item, viewer {2} with clearance {3}")
  @CsvSource({
    "ORGANIZATION, INTERNAL,     IT,          INTERNAL",
    "ORGANIZATION, CONFIDENTIAL, IT,          INTERNAL",
    "ORGANIZATION, CONFIDENTIAL, HR,          CONFIDENTIAL",
    "ORGANIZATION, RESTRICTED,   HR,          CONFIDENTIAL",
    "ORGANIZATION, RESTRICTED,   IT,          RESTRICTED",
    "ORGANIZATION, INTERNAL,     HR+auditors, RESTRICTED",
    "DEPARTMENT,   INTERNAL,     HR,          INTERNAL",
    "DEPARTMENT,   INTERNAL,     IT,          RESTRICTED",
    "DEPARTMENT,   INTERNAL,     IT+auditors, RESTRICTED",
    "DEPARTMENT,   CONFIDENTIAL, HR,          INTERNAL",
    "DEPARTMENT,   CONFIDENTIAL, HR,          RESTRICTED",
    "DEPARTMENT,   RESTRICTED,   IT,          INTERNAL",
    "DEPARTMENT,   RESTRICTED,   HR+auditors, RESTRICTED",
    "GROUPS,       INTERNAL,     IT+auditors, INTERNAL",
    "GROUPS,       INTERNAL,     IT,          RESTRICTED",
    "GROUPS,       INTERNAL,     HR,          INTERNAL",
    "GROUPS,       INTERNAL,     HR+auditors, INTERNAL",
    "GROUPS,       CONFIDENTIAL, IT+auditors, INTERNAL",
    "GROUPS,       CONFIDENTIAL, IT+auditors, CONFIDENTIAL",
    "GROUPS,       CONFIDENTIAL, IT,          CONFIDENTIAL",
    "GROUPS,       RESTRICTED,   HR,          CONFIDENTIAL",
    "GROUPS,       RESTRICTED,   HR+auditors, RESTRICTED",
    "GROUPS,       RESTRICTED,   IT,          INTERNAL",
    "GROUPS,       RESTRICTED,   IT+auditors, RESTRICTED"
  })
  void theSqlFilterAgreesWithTheEvaluator(
      Visibility visibility, Classification classification, String who, Classification clearance) {
    AccessPolicy policy = hrPolicy(visibility, classification);
    Viewer viewer = viewer(who, clearance);
    boolean expected = evaluator.canSee(viewer, policy);
    ItemId published = fixtures.published(hrType, hrOwner, policy);
    ItemId inReview = fixtures.submitted(hrType, hrOwner, policy);
    Paging all = new Paging(0, Paging.MAX_SIZE);

    assertThat(listed(queries.visibleTo(viewer, Optional.empty(), all).items(), published))
        .as("item list")
        .isEqualTo(expected);
    assertThat(listed(queries.awaitingReview(viewer, all).items(), inReview))
        .as("review queue")
        .isEqualTo(expected);
  }
}
