package rw.ulk.iokms.access.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.shared.domain.UserId;

/** The small value types of the access application layer. */
class AccessValuesTest {

  private static final UserId ID = new UserId("kc-1");

  @Test
  void aSignedInUserWithoutNameIsShownByUsername() {
    assertThat(new SignedInUser(ID, "alice", null, Set.of(), Set.of()).displayName())
        .isEqualTo("alice");
    assertThat(new SignedInUser(ID, "alice", "  ", Set.of(), Set.of()).displayName())
        .isEqualTo("alice");
    assertThat(new SignedInUser(ID, "alice", "Alice U.", Set.of(), Set.of()).displayName())
        .isEqualTo("Alice U.");
  }

  @Test
  void missingClaimsBecomeEmpty() {
    SignedInUser user = new SignedInUser(ID, null, null, null, null);

    assertThat(user.username()).isEmpty();
    assertThat(user.displayName()).isEmpty();
    assertThat(user.roles()).isEmpty();
    assertThat(user.groups()).isEmpty();
  }

  @Test
  void rolesAndGroupsAreCopiedAndRolesCanBeAsked() {
    Set<String> roles = new HashSet<>(Set.of("author"));
    SignedInUser user = new SignedInUser(ID, "a", "A", roles, Set.of("auditors"));
    roles.add("admin");

    assertThat(user.hasRole("author")).isTrue();
    assertThat(user.hasRole("admin")).isFalse();
  }

  @Test
  void aSignedInUserNeedsAnId() {
    assertThatThrownBy(() -> new SignedInUser(null, "a", "A", Set.of(), Set.of()))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void aNewcomerProfileHasNoDepartmentAndInternalClearance() {
    assertThat(UserProfile.newcomer())
        .isEqualTo(new UserProfile(Optional.empty(), "", Classification.INTERNAL));
  }

  @Test
  void aProfileNeedsDepartmentAndClearanceAndDefaultsTheName() {
    assertThat(new UserProfile(Optional.empty(), null, Classification.INTERNAL).departmentName())
        .isEmpty();
    assertThatThrownBy(() -> new UserProfile(null, "", Classification.INTERNAL))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new UserProfile(Optional.empty(), "", null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void meCopiesItsRoles() {
    List<String> roles = new ArrayList<>(List.of("reader"));
    Me me = new Me("id", "u", "U", "", roles, Classification.INTERNAL);
    roles.add("admin");

    assertThat(me.roles()).containsExactly("reader");
  }
}
