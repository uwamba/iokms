package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NumberRuleTest {

  private final NumberRule rule = new NumberRule();
  private final FieldDefinition field =
      FieldDefinition.of("hours", "Hours", FieldType.NUMBER, false);

  @ParameterizedTest
  @ValueSource(strings = {"4", "0", "-3", "2.5", " 4 ", "1e3"})
  void acceptsNumbers(String value) {
    assertThat(rule.violation(field, value)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"four", "4h", "4,5", "1.2.3"})
  void rejectsNonNumbers(String value) {
    assertThat(rule.violation(field, value)).contains("must be a number");
  }
}
