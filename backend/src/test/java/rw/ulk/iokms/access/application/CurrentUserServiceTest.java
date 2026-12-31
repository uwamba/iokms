package rw.ulk.iokms.access.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

class CurrentUserServiceTest {

  private static final DepartmentId IT = new DepartmentId(UUID.randomUUID());

  private static final SignedInUser ALICE =
      new SignedInUser(
          new UserId("kc-alice"),
          "alice",
          "Alice Uwase",
          Set.of("reader", "author"),
          Set.of("auditors"));

  /** Records every call, answers with a fixed profile. */
  private static final class FakeDirectory implements UserDirectory {
    private final UserProfile answer;
    private final List<String> calls = new ArrayList<>();

    FakeDirectory(UserProfile answer) {
      this.answer = answer;
    }

    @Override
    public UserProfile profileOf(UserId id, String displayName) {
      calls.add(id.value() + "|" + displayName);
      return answer;
    }
  }

  private final FakeDirectory itConfidential =
      new FakeDirectory(new UserProfile(Optional.of(IT), "IT", Classification.CONFIDENTIAL));

  @Test
  void meCombinesTheTokenWithTheStoredProfile() {
    Me me = new CurrentUserService(itConfidential).me(ALICE);

    assertThat(me)
        .isEqualTo(
            new Me(
                "kc-alice",
                "alice",
                "Alice Uwase",
                "IT",
                List.of("author", "reader"),
                Classification.CONFIDENTIAL));
  }

  @Test
  void theDirectoryIsAskedWithTheTokenSubjectAndName() {
    new CurrentUserService(itConfidential).me(ALICE);

    assertThat(itConfidential.calls).containsExactly("kc-alice|Alice Uwase");
  }

  @Test
  void aNewcomerHasNoDepartmentAndTheLowestClearance() {
    Me me = new CurrentUserService(new FakeDirectory(UserProfile.newcomer())).me(ALICE);

    assertThat(me.department()).isEmpty();
    assertThat(me.clearance()).isEqualTo(Classification.INTERNAL);
  }

  @Test
  void theViewerTakesGroupsFromTheTokenAndDepartmentAndClearanceFromTheDirectory() {
    Viewer viewer = new CurrentUserService(itConfidential).viewer(ALICE);

    assertThat(viewer)
        .isEqualTo(
            new Viewer(
                new UserId("kc-alice"),
                Optional.of(IT),
                Set.of("auditors"),
                Classification.CONFIDENTIAL));
  }

  @Test
  void needsADirectory() {
    assertThatThrownBy(() -> new CurrentUserService(null)).isInstanceOf(NullPointerException.class);
  }
}
