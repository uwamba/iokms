package rw.ulk.iokms.taxonomy.domain;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * One field of a knowledge type, for example "Recovery time in hours, number, required".
 *
 * @param key stored name in snake_case, e.g. {@code recovery_time_hours}; never shown to users
 * @param label name shown to users; may be renamed without touching stored values
 * @param type kind of value
 * @param required whether a value must be given
 * @param choices allowed values; only for {@link FieldType#CHOICE}, empty otherwise
 */
public record FieldDefinition(
    String key, String label, FieldType type, boolean required, List<String> choices) {

  private static final Pattern KEY = Pattern.compile("[a-z][a-z0-9_]*");

  public FieldDefinition {
    if (key == null || !KEY.matcher(key).matches()) {
      throw new IllegalArgumentException("key must be snake_case: " + key);
    }
    if (label == null || label.isBlank()) {
      throw new IllegalArgumentException("label must not be blank");
    }
    Objects.requireNonNull(type, "type");
    label = label.strip();
    choices = choices == null ? List.of() : List.copyOf(choices);
    if (type == FieldType.CHOICE && choices.isEmpty()) {
      throw new IllegalArgumentException("a CHOICE field needs at least one choice");
    }
    if (type != FieldType.CHOICE && !choices.isEmpty()) {
      throw new IllegalArgumentException("only a CHOICE field may have choices");
    }
  }

  /** A field of any type except {@link FieldType#CHOICE}. */
  public static FieldDefinition of(String key, String label, FieldType type, boolean required) {
    return new FieldDefinition(key, label, type, required, List.of());
  }

  /** A {@link FieldType#CHOICE} field with its allowed values. */
  public static FieldDefinition choice(
      String key, String label, boolean required, List<String> choices) {
    return new FieldDefinition(key, label, FieldType.CHOICE, required, choices);
  }
}
