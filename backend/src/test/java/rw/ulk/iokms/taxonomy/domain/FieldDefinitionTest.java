package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class FieldDefinitionTest {

  @Test
  void keepsItsValuesAndTrimsTheLabel() {
    FieldDefinition field =
        FieldDefinition.of("recovery_time_hours", "  Recovery time  ", FieldType.NUMBER, true);

    assertThat(field.key()).isEqualTo("recovery_time_hours");
    assertThat(field.label()).isEqualTo("Recovery time");
    assertThat(field.type()).isEqualTo(FieldType.NUMBER);
    assertThat(field.required()).isTrue();
    assertThat(field.choices()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"system", "a1", "last_test_date"})
  void acceptsSnakeCaseKeys(String key) {
    assertThat(FieldDefinition.of(key, "Label", FieldType.TEXT, false).key()).isEqualTo(key);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"System", "1system", "_system", "has space", "with-dash"})
  void rejectsKeysThatAreNotSnakeCase(String key) {
    assertThatThrownBy(() -> FieldDefinition.of(key, "Label", FieldType.TEXT, false))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("key must be snake_case");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void rejectsABlankLabel(String label) {
    assertThatThrownBy(() -> FieldDefinition.of("system", label, FieldType.TEXT, false))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("label must not be blank");
  }

  @Test
  void rejectsAMissingType() {
    assertThatThrownBy(() -> FieldDefinition.of("system", "System", null, false))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void choiceFieldKeepsACopyOfItsChoices() {
    List<String> choices = new ArrayList<>(List.of("Low", "High"));

    FieldDefinition field = FieldDefinition.choice("impact", "Impact", false, choices);
    choices.add("Changed later");

    assertThat(field.type()).isEqualTo(FieldType.CHOICE);
    assertThat(field.choices()).containsExactly("Low", "High");
  }

  @Test
  void choiceFieldNeedsAtLeastOneChoice() {
    assertThatThrownBy(() -> FieldDefinition.choice("impact", "Impact", false, List.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("a CHOICE field needs at least one choice");
  }

  @Test
  void nullChoicesMeanNoChoices() {
    assertThat(new FieldDefinition("system", "System", FieldType.TEXT, false, null).choices())
        .isEmpty();
  }

  @ParameterizedTest
  @EnumSource(value = FieldType.class, names = "CHOICE", mode = EnumSource.Mode.EXCLUDE)
  void onlyAChoiceFieldMayHaveChoices(FieldType type) {
    assertThatThrownBy(() -> new FieldDefinition("system", "System", type, false, List.of("A")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("only a CHOICE field may have choices");
  }
}
