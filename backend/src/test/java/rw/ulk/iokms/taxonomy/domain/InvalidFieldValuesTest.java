package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.shared.domain.DomainException.Detail;
import rw.ulk.iokms.shared.domain.ErrorKind;

class InvalidFieldValuesTest {

  private final InvalidFieldValues invalid =
      new InvalidFieldValues(
          List.of(
              new FieldError("recovery_time_hours", "must be a number"),
              new FieldError("system", "is required")));

  @Test
  void isAnInputErrorWithAStableCode() {
    assertThat(invalid.kind()).isEqualTo(ErrorKind.INVALID);
    assertThat(invalid.code()).isEqualTo("FIELD_INVALID");
  }

  @Test
  void reportsEveryFieldErrorAsADetailInOrder() {
    assertThat(invalid.details())
        .containsExactly(
            new Detail("recovery_time_hours", "must be a number"),
            new Detail("system", "is required"));
  }
}
