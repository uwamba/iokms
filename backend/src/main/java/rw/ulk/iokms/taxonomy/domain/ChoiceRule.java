package rw.ulk.iokms.taxonomy.domain;

import java.util.Optional;

/** CHOICE: exactly one of the field's allowed values. */
final class ChoiceRule implements FieldRule {

  @Override
  public Optional<String> violation(FieldDefinition field, String value) {
    return field.choices().contains(value)
        ? Optional.empty()
        : Optional.of("must be one of: " + String.join(", ", field.choices()));
  }
}
