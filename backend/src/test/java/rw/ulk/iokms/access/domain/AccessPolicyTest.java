package rw.ulk.iokms.access.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

class AccessPolicyTest {

  private static final DepartmentId HR = DepartmentId.newId();

  @Test
  void keepsItsValues() {
    AccessPolicy policy = AccessPolicy.of(Visibility.DEPARTMENT, Classification.CONFIDENTIAL, HR);

    assertThat(policy.visibility()).isEqualTo(Visibility.DEPARTMENT);
    assertThat(policy.classification()).isEqualTo(Classification.CONFIDENTIAL);
    assertThat(policy.ownerDepartment()).isEqualTo(HR);
    assertThat(policy.allowedGroups()).isEmpty();
  }

  @Test
  void groupsPolicyKeepsACopyOfItsGroups() {
    Set<String> groups = new HashSet<>(Set.of("auditors"));

    AccessPolicy policy = AccessPolicy.forGroups(Classification.INTERNAL, HR, groups);
    groups.add("added later");

    assertThat(policy.visibility()).isEqualTo(Visibility.GROUPS);
    assertThat(policy.allowedGroups()).containsExactly("auditors");
  }

  @Test
  void groupsPolicyNeedsAtLeastOneGroup() {
    assertThatThrownBy(() -> AccessPolicy.forGroups(Classification.INTERNAL, HR, Set.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("GROUPS visibility needs at least one allowed group");
    assertThatThrownBy(() -> AccessPolicy.forGroups(Classification.INTERNAL, HR, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @EnumSource(value = Visibility.class, names = "GROUPS", mode = EnumSource.Mode.EXCLUDE)
  void onlyAGroupsPolicyMayListGroups(Visibility visibility) {
    assertThatThrownBy(
            () -> new AccessPolicy(visibility, Classification.INTERNAL, HR, Set.of("auditors")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("only GROUPS visibility may list allowed groups");
  }

  @Test
  void rejectsMissingParts() {
    assertThatThrownBy(() -> AccessPolicy.of(null, Classification.INTERNAL, HR))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> AccessPolicy.of(Visibility.ORGANIZATION, null, HR))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () -> AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, null))
        .isInstanceOf(NullPointerException.class);
  }
}
