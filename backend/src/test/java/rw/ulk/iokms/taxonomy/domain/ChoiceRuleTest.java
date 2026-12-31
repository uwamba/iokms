package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChoiceRuleTest {

  private final ChoiceRule rule = new ChoiceRule();
  private final FieldDefinition field =
      FieldDefinition.choice("impact", "Impact", false, List.of("Low", "High"));

  @Test
  void acceptsAnAllowedValue() {
    assertThat(rule.violation(field, "High")).isEmpty();
  }

  @Test
  void rejectsOtherValuesAndNamesTheChoices() {
    assertThat(rule.violation(field, "high")).contains("must be one of: Low, High");
    assertThat(rule.violation(field, "Medium")).contains("must be one of: Low, High");
  }
}
