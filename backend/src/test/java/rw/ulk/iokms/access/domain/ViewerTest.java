package rw.ulk.iokms.access.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

class ViewerTest {

  private static final UserId USER = new UserId("jdoe");
  private static final DepartmentId IT = DepartmentId.newId();

  @Test
  void keepsACopyOfItsGroups() {
    Set<String> groups = new HashSet<>(Set.of("it-ops"));

    Viewer viewer = new Viewer(USER, Optional.of(IT), groups, Classification.INTERNAL);
    groups.add("added later");

    assertThat(viewer.groups()).containsExactly("it-ops");
  }

  @Test
  void nullGroupsMeanNoGroups() {
    assertThat(new Viewer(USER, Optional.of(IT), null, Classification.INTERNAL).groups()).isEmpty();
  }

  @Test
  void rejectsMissingParts() {
    assertThatThrownBy(() -> new Viewer(null, Optional.of(IT), Set.of(), Classification.INTERNAL))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Viewer(USER, null, Set.of(), Classification.INTERNAL))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Viewer(USER, Optional.of(IT), Set.of(), null))
        .isInstanceOf(NullPointerException.class);
  }
}
