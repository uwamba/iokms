package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextRuleTest {

  private final TextRule rule = new TextRule();
  private final FieldDefinition field = FieldDefinition.of("note", "Note", FieldType.TEXT, false);

  @Test
  void acceptsTextUpToTheLimit() {
    assertThat(rule.violation(field, "x".repeat(TextRule.MAX_LENGTH))).isEmpty();
  }

  @Test
  void rejectsTextOverTheLimit() {
    assertThat(rule.violation(field, "x".repeat(TextRule.MAX_LENGTH + 1)))
        .contains("must be at most 5000 characters");
  }
}
