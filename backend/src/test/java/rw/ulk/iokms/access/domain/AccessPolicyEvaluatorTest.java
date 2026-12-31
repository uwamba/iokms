package rw.ulk.iokms.access.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/** The access rules of spec D2 §4 as a decision table. Deny by default. */
class AccessPolicyEvaluatorTest {

  private static final DepartmentId HR = DepartmentId.newId();
  private static final DepartmentId IT = DepartmentId.newId();
  private static final Set<String> ALLOWED_GROUPS = Set.of("auditors", "hr-partners");

  private final AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();

  /** An HR item; GROUPS policies allow {@link #ALLOWED_GROUPS}. */
  private static AccessPolicy hrPolicy(Visibility visibility, Classification classification) {
    return visibility == Visibility.GROUPS
        ? AccessPolicy.forGroups(classification, HR, ALLOWED_GROUPS)
        : AccessPolicy.of(visibility, classification, HR);
  }

  /** A viewer written as "HR", "IT", "HR+auditors" or "IT+auditors". */
  private static Viewer viewer(String who, Classification clearance) {
    DepartmentId dept = who.startsWith("HR") ? HR : IT;
    Set<String> groups = who.endsWith("+auditors") ? Set.of("auditors", "staff") : Set.of("staff");
    return new Viewer(new UserId("someone"), Optional.of(dept), groups, clearance);
  }

  @ParameterizedTest(name = "{0} {1} HR item, viewer {2} with clearance {3}: {4}")
  @CsvSource({
    // Organization: every department matches; only the clearance decides
    "ORGANIZATION, INTERNAL,     IT,          INTERNAL,     ALLOWED",
    "ORGANIZATION, CONFIDENTIAL, IT,          INTERNAL,     BELOW_CLEARANCE",
    "ORGANIZATION, CONFIDENTIAL, HR,          CONFIDENTIAL, ALLOWED",
    "ORGANIZATION, RESTRICTED,   HR,          CONFIDENTIAL, BELOW_CLEARANCE",
    "ORGANIZATION, RESTRICTED,   IT,          RESTRICTED,   ALLOWED",
    "ORGANIZATION, INTERNAL,     HR+auditors, RESTRICTED,   ALLOWED",
    // Department: own department only; groups do not help
    "DEPARTMENT,   INTERNAL,     HR,          INTERNAL,     ALLOWED",
    "DEPARTMENT,   INTERNAL,     IT,          RESTRICTED,   NO_MATCH",
    "DEPARTMENT,   INTERNAL,     IT+auditors, RESTRICTED,   NO_MATCH",
    "DEPARTMENT,   CONFIDENTIAL, HR,          INTERNAL,     BELOW_CLEARANCE",
    "DEPARTMENT,   CONFIDENTIAL, HR,          RESTRICTED,   ALLOWED",
    "DEPARTMENT,   RESTRICTED,   IT,          INTERNAL,     NO_MATCH",
    "DEPARTMENT,   RESTRICTED,   HR+auditors, RESTRICTED,   ALLOWED",
    // Groups: own department or an allowed group
    "GROUPS,       INTERNAL,     IT+auditors, INTERNAL,     ALLOWED",
    "GROUPS,       INTERNAL,     IT,          RESTRICTED,   NO_MATCH",
    "GROUPS,       INTERNAL,     HR,          INTERNAL,     ALLOWED",
    "GROUPS,       INTERNAL,     HR+auditors, INTERNAL,     ALLOWED",
    "GROUPS,       CONFIDENTIAL, IT+auditors, INTERNAL,     BELOW_CLEARANCE",
    "GROUPS,       CONFIDENTIAL, IT+auditors, CONFIDENTIAL, ALLOWED",
    "GROUPS,       CONFIDENTIAL, IT,          CONFIDENTIAL, NO_MATCH",
    "GROUPS,       RESTRICTED,   HR,          CONFIDENTIAL, BELOW_CLEARANCE",
    "GROUPS,       RESTRICTED,   HR+auditors, RESTRICTED,   ALLOWED",
    "GROUPS,       RESTRICTED,   IT,          INTERNAL,     NO_MATCH",
    "GROUPS,       RESTRICTED,   IT+auditors, RESTRICTED,   ALLOWED"
  })
  void decides(
      Visibility visibility,
      Classification classification,
      String who,
      Classification clearance,
      AccessDecision expected) {
    Viewer viewer = viewer(who, clearance);
    AccessPolicy policy = hrPolicy(visibility, classification);

    assertThat(evaluator.decide(viewer, policy)).isEqualTo(expected);
    assertThat(evaluator.canSee(viewer, policy)).isEqualTo(expected == AccessDecision.ALLOWED);
  }

  @Test
  void aViewerWithoutGroupsIsNotMatchedByAGroupsPolicyOfAnotherDepartment() {
    Viewer noGroups =
        new Viewer(new UserId("x"), Optional.of(IT), Set.of(), Classification.RESTRICTED);
    AccessPolicy policy = AccessPolicy.forGroups(Classification.INTERNAL, HR, ALLOWED_GROUPS);

    assertThat(evaluator.decide(noGroups, policy)).isEqualTo(AccessDecision.NO_MATCH);
  }

  @Test
  void aViewerWithoutDepartmentSeesOnlyOrganizationWideItems() {
    Viewer newcomer =
        new Viewer(new UserId("new"), Optional.empty(), Set.of(), Classification.RESTRICTED);

    assertThat(
            evaluator.decide(
                newcomer, AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, HR)))
        .isEqualTo(AccessDecision.ALLOWED);
    assertThat(
            evaluator.decide(
                newcomer, AccessPolicy.of(Visibility.DEPARTMENT, Classification.INTERNAL, HR)))
        .isEqualTo(AccessDecision.NO_MATCH);
    assertThat(
            evaluator.decide(
                newcomer, AccessPolicy.forGroups(Classification.INTERNAL, HR, ALLOWED_GROUPS)))
        .isEqualTo(AccessDecision.NO_MATCH);
  }

  @Test
  void onlyAllowedIsAllowed() {
    assertThat(AccessDecision.ALLOWED.isAllowed()).isTrue();
    assertThat(AccessDecision.NO_MATCH.isAllowed()).isFalse();
    assertThat(AccessDecision.BELOW_CLEARANCE.isAllowed()).isFalse();
  }

  @Test
  void rejectsAMissingViewerOrPolicy() {
    AccessPolicy policy = hrPolicy(Visibility.ORGANIZATION, Classification.INTERNAL);
    Viewer viewer = viewer("HR", Classification.INTERNAL);

    assertThatThrownBy(() -> evaluator.decide(null, policy))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> evaluator.decide(viewer, null))
        .isInstanceOf(NullPointerException.class);
  }
}
