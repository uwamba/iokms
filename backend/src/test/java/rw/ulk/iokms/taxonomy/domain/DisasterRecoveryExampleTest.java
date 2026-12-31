package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The IT department example from spec D2 §3, used as an acceptance test. */
class DisasterRecoveryExampleTest {

  private final FieldValuesValidator validator = new FieldValuesValidator();

  private final KnowledgeType disasterRecovery =
      KnowledgeType.create(
          DepartmentId.newId(),
          "Disaster recovery",
          180,
          List.of(
              FieldDefinition.of("system", "System", FieldType.TEXT, true),
              FieldDefinition.of(
                  "recovery_time_hours", "Recovery time in hours", FieldType.NUMBER, true),
              FieldDefinition.of("last_test_date", "Last test date", FieldType.DATE, false),
              FieldDefinition.of("runbook_owner", "Runbook owner", FieldType.PERSON, false)));

  /** Item "Core database recovery" as filled in the spec. */
  private Map<String, String> coreDatabaseRecovery() {
    Map<String, String> values = new HashMap<>();
    values.put("system", "Core insurance database");
    values.put("recovery_time_hours", "4");
    values.put("last_test_date", "2026-11-12");
    values.put("runbook_owner", "infrastructure.lead");
    return values;
  }

  @Test
  void theSpecExampleIsValid() {
    assertThat(validator.errors(disasterRecovery, coreDatabaseRecovery())).isEmpty();
  }

  @Test
  void aMissingSystemAndAWrongRecoveryTimeAreBothReported() {
    Map<String, String> values = coreDatabaseRecovery();
    values.remove("system");
    values.put("recovery_time_hours", "four hours");

    assertThatThrownBy(() -> validator.check(disasterRecovery, values))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(
                        new FieldError("system", "is required"),
                        new FieldError("recovery_time_hours", "must be a number")));
  }
}
