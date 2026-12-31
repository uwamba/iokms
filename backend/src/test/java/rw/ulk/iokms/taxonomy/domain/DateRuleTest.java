package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DateRuleTest {

  private final DateRule rule = new DateRule();
  private final FieldDefinition field =
      FieldDefinition.of("tested", "Tested", FieldType.DATE, false);

  @ParameterizedTest
  @ValueSource(strings = {"2026-11-12", " 2026-11-12 ", "2028-02-29"})
  void acceptsIsoDates(String value) {
    assertThat(rule.violation(field, value)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"12 Nov 2026", "2026-13-01", "2027-02-29", "12/11/2026"})
  void rejectsOtherFormatsAndImpossibleDates(String value) {
    assertThat(rule.violation(field, value)).contains("must be a date like 2026-11-12");
  }
}
