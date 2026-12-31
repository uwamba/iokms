package rw.ulk.iokms.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UserIdTest {

  @Test
  void keepsItsValue() {
    assertThat(new UserId("6f1c2a9e").value()).isEqualTo("6f1c2a9e");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "  ")
  void rejectsABlankValue(String value) {
    assertThatThrownBy(() -> new UserId(value))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("user id must not be blank");
  }
}
