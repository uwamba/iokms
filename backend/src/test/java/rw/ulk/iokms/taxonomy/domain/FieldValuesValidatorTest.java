package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FieldValuesValidatorTest {

  private final FieldValuesValidator validator = new FieldValuesValidator();

  private final KnowledgeType type =
      KnowledgeType.create(
          DepartmentId.newId(),
          "Incident",
          90,
          List.of(
              FieldDefinition.of("summary", "Summary", FieldType.TEXT, true),
              FieldDefinition.of("hours", "Hours", FieldType.NUMBER, false),
              FieldDefinition.of("occurred", "Occurred", FieldType.DATE, false),
              FieldDefinition.choice("impact", "Impact", false, List.of("Low", "High")),
              FieldDefinition.of("reporter", "Reporter", FieldType.PERSON, false),
              FieldDefinition.of("link", "Link", FieldType.LINK, false),
              FieldDefinition.of("evidence", "Evidence", FieldType.FILE, false)));

  @Test
  void acceptsValidValuesForEveryType() {
    Map<String, String> values =
        Map.of(
            "summary", "Mail server down",
            "hours", "2.5",
            "occurred", "2026-11-12",
            "impact", "High",
            "reporter", "jdoe",
            "link", "https://tickets.example.rw/42",
            "evidence", "files/42/log.txt");

    assertThat(validator.errors(type, values)).isEmpty();
  }

  @Test
  void appliesTheRuleOfEachFieldsType() {
    Map<String, String> values =
        Map.of(
            "summary", "x".repeat(TextRule.MAX_LENGTH + 1),
            "hours", "two",
            "occurred", "yesterday",
            "impact", "Medium",
            "reporter", "John Doe",
            "link", "ftp://x",
            "evidence", "my file.txt");

    assertThat(validator.errors(type, values))
        .extracting(FieldError::field)
        .containsExactly("summary", "hours", "occurred", "impact", "reporter", "link", "evidence");
  }

  @Test
  void reportsAMissingOrBlankRequiredField() {
    assertThat(validator.errors(type, Map.of()))
        .containsExactly(new FieldError("summary", "is required"));
    assertThat(validator.errors(type, Map.of("summary", "  ")))
        .containsExactly(new FieldError("summary", "is required"));
  }

  @Test
  void acceptsMissingAndEmptyOptionalFields() {
    Map<String, String> values = new HashMap<>();
    values.put("summary", "Mail server down");
    values.put("hours", "");
    values.put("impact", null);

    assertThat(validator.errors(type, values)).isEmpty();
  }

  @Test
  void reportsUnknownFieldsInSortedOrderAfterDefinedFields() {
    Map<String, String> values = Map.of("zeta", "1", "alpha", "2", "hours", "x");

    assertThat(validator.errors(type, values))
        .containsExactly(
            new FieldError("summary", "is required"),
            new FieldError("hours", "must be a number"),
            new FieldError("alpha", "is not a field of Incident"),
            new FieldError("zeta", "is not a field of Incident"));
  }

  @Test
  void checkPassesSilentlyWhenValid() {
    validator.check(type, Map.of("summary", "Mail server down"));

    assertThat(validator.errors(type, Map.of("summary", "Mail server down"))).isEmpty();
  }

  @Test
  void checkThrowsWithEveryError() {
    assertThatThrownBy(() -> validator.check(type, Map.of("hours", "x")))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(
                        new FieldError("summary", "is required"),
                        new FieldError("hours", "must be a number")))
        .hasMessage("Invalid field values: [summary is required, hours must be a number]");
  }

  @Test
  void rejectsMissingTypeOrValues() {
    assertThatThrownBy(() -> validator.errors(null, Map.of()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> validator.errors(type, null)).isInstanceOf(NullPointerException.class);
  }
}
