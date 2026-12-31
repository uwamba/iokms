package rw.ulk.iokms.taxonomy.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.taxonomy.application.TypeInput.FieldInput;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;

class TypeInputCheckTest {

  private static final KnowledgeType EXISTING =
      KnowledgeType.create(
          DepartmentId.newId(),
          "Disaster recovery",
          180,
          List.of(
              FieldDefinition.of("system", "System", FieldType.TEXT, true),
              FieldDefinition.of("hours", "Recovery time", FieldType.NUMBER, true)));

  private static FieldInput field(String key, String label, String type, String... choices) {
    return new FieldInput(key, label, type, true, Arrays.asList(choices));
  }

  private static List<FieldError> errors(TypeInput input) {
    return TypeInputCheck.errors(input, Optional.empty());
  }

  private static List<FieldError> update(FieldInput... fields) {
    return TypeInputCheck.errors(
        new TypeInput("Disaster recovery", 180, List.of(fields)), Optional.of(EXISTING));
  }

  @Test
  void aCompleteTypeHasNoErrors() {
    assertThat(
            errors(
                new TypeInput(
                    "Disaster recovery",
                    1,
                    List.of(
                        field("recovery_time_hours", "Recovery time", "NUMBER"),
                        field("tier", "Tier", "CHOICE", "Gold", "Silver")))))
        .isEmpty();
  }

  @Test
  void theNameAndTheCycleAreRequired() {
    assertThat(errors(new TypeInput(" ", 0, List.of())))
        .containsExactly(
            new FieldError("name", "is required"),
            new FieldError("reviewCycleDays", "must be at least 1 day"));
    assertThat(errors(new TypeInput(null, null, null)))
        .extracting(FieldError::field)
        .containsExactly("name", "reviewCycleDays");
  }

  @Test
  void everyProblemOfEveryFieldIsReportedAtOnceWithItsPath() {
    List<FieldError> errors =
        errors(
            new TypeInput(
                "Runbook",
                90,
                List.of(
                    field("Recovery Time", "", "NUMBER"),
                    field("tier", "Tier", "CHOICE"),
                    field("tier", "Tier again", "TEXT", "x"),
                    field("owner", "Owner", "COLOUR"))));

    assertThat(errors)
        .containsExactly(
            new FieldError("fields[0].label", "is required"),
            new FieldError("fields[0].key", "must be snake_case, e.g. recovery_time_hours"),
            new FieldError("fields[1].choices", "needs at least one choice"),
            new FieldError("fields[2].key", "is used by another field"),
            new FieldError("fields[2].choices", "may only be set for a choice field"),
            new FieldError(
                "fields[3].type",
                "must be one of [TEXT, NUMBER, DATE, CHOICE, PERSON, LINK, FILE]"));
  }

  @Test
  void choicesMustNotRepeatOrBeBlank() {
    assertThat(
            errors(
                new TypeInput("T", 1, List.of(field("tier", "Tier", "CHOICE", "Gold", " Gold ")))))
        .containsExactly(new FieldError("fields[0].choices", "must not repeat or be blank"));
    assertThat(errors(new TypeInput("T", 1, List.of(field("tier", "Tier", "CHOICE", "Gold", " ")))))
        .containsExactly(new FieldError("fields[0].choices", "must not repeat or be blank"));
    assertThat(
            errors(new TypeInput("T", 1, List.of(field("tier", "Tier", "CHOICE", "Gold", null)))))
        .containsExactly(new FieldError("fields[0].choices", "must not repeat or be blank"));
  }

  @Test
  void onUpdateLabelsMayBeRenamedAndFieldsAddedAtTheEnd() {
    assertThat(
            update(
                field("system", "Affected system", "TEXT"),
                field("hours", "Hours to recover", "NUMBER"),
                field("tested_on", "Last tested", "DATE")))
        .isEmpty();
  }

  @Test
  void onUpdateAnExistingFieldKeepsItsKeyAndItsType() {
    assertThat(update(field("platform", "System", "TEXT"), field("hours", "Hours", "TEXT")))
        .containsExactly(
            new FieldError("fields[0].key", "cannot change once items may use it"),
            new FieldError("fields[1].type", "cannot change once items may use it"));
  }

  @Test
  void onUpdateAnExistingFieldCannotBeRemovedOrMoved() {
    assertThat(update(field("system", "System", "TEXT")))
        .containsExactly(new FieldError("fields[1].key", "cannot change once items may use it"));
    assertThat(update(field("hours", "Hours", "NUMBER"), field("system", "System", "TEXT")))
        .extracting(FieldError::field)
        .contains("fields[0].key", "fields[1].key");
  }

  @Test
  void aCheckedFieldBecomesItsDomainDefinitionWithTrimmedChoices() {
    FieldDefinition tier =
        TypeInputCheck.definition(
            new FieldInput("tier", "Tier", "CHOICE", null, List.of(" Gold ")));

    assertThat(tier).isEqualTo(FieldDefinition.choice("tier", "Tier", false, List.of("Gold")));
  }
}
