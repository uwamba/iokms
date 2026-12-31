package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ItemIdTest {

  @Test
  void rejectsNull() {
    assertThatThrownBy(() -> new ItemId(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void newIdsAreUnique() {
    assertThat(ItemId.newId()).isNotEqualTo(ItemId.newId());
  }
}
