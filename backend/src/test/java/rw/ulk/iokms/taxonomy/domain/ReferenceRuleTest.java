package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReferenceRuleTest {

  private static final String REJECTED =
      "must be an id without spaces, at most " + ReferenceRule.MAX_LENGTH + " characters";

  private final ReferenceRule rule = new ReferenceRule();
  private final FieldDefinition field =
      FieldDefinition.of("owner", "Owner", FieldType.PERSON, false);

  @ParameterizedTest
  @ValueSource(strings = {"jdoe", "6f1c2a9e-1b7d-4c4f-9a43-0e6b9d1d2c11", "files/2026/runbook.pdf"})
  void acceptsIds(String value) {
    assertThat(rule.violation(field, value)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"John Doe", " jdoe", "jdoe\t"})
  void rejectsIdsWithSpaces(String value) {
    assertThat(rule.violation(field, value)).contains(REJECTED);
  }

  @ParameterizedTest
  @ValueSource(ints = {ReferenceRule.MAX_LENGTH})
  void acceptsAnIdAtTheLimit(int length) {
    assertThat(rule.violation(field, "x".repeat(length))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(ints = {ReferenceRule.MAX_LENGTH + 1})
  void rejectsAnIdOverTheLimit(int length) {
    assertThat(rule.violation(field, "x".repeat(length))).contains(REJECTED);
  }
}
