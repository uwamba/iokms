package rw.ulk.iokms.taxonomy.application;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import rw.ulk.iokms.taxonomy.application.TypeInput.FieldInput;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;

/**
 * Every problem in a {@link TypeInput} at once, with the paths and reasons of {@code
 * docs/api-contract.md}, so the form can mark each value. The domain records refuse the same
 * values, but stop at the first one.
 */
public final class TypeInputCheck {

  static final String REQUIRED = "is required";
  static final String SNAKE_CASE = "must be snake_case, e.g. recovery_time_hours";
  static final String DUPLICATE_KEY = "is used by another field";
  static final String NEEDS_CHOICE = "needs at least one choice";
  static final String CHOICE_ONLY = "may only be set for a choice field";
  static final String BAD_CHOICES = "must not repeat or be blank";
  static final String LOCKED = "cannot change once items may use it";
  static final String MIN_CYCLE = "must be at least 1 day";

  private static final Pattern KEY = Pattern.compile("[a-z][a-z0-9_]*");

  private TypeInputCheck() {}

  /**
   * @param existing the type being changed, whose fields items may already use; empty for a new
   *     type
   * @return no errors when the input can become a type
   */
  public static List<FieldError> errors(TypeInput input, Optional<KnowledgeType> existing) {
    List<FieldError> errors = new ArrayList<>();
    if (input.name() == null || input.name().isBlank()) {
      errors.add(new FieldError("name", REQUIRED));
    }
    if (input.reviewCycleDays() == null || input.reviewCycleDays() < 1) {
      errors.add(new FieldError("reviewCycleDays", MIN_CYCLE));
    }
    List<FieldDefinition> locked = existing.map(KnowledgeType::fields).orElse(List.of());
    Set<String> keys = new HashSet<>();
    for (int i = 0; i < input.fields().size(); i++) {
      Optional<FieldDefinition> before =
          i < locked.size() ? Optional.of(locked.get(i)) : Optional.empty();
      errors.addAll(fieldErrors(i, input.fields().get(i), before, keys));
    }
    for (int i = input.fields().size(); i < locked.size(); i++) {
      errors.add(new FieldError(path(i, "key"), LOCKED));
    }
    return errors;
  }

  private static List<FieldError> fieldErrors(
      int i, FieldInput field, Optional<FieldDefinition> before, Set<String> keys) {
    List<FieldError> errors = new ArrayList<>();
    if (field.label() == null || field.label().isBlank()) {
      errors.add(new FieldError(path(i, "label"), REQUIRED));
    }
    keyError(field, before, keys)
        .ifPresent(reason -> errors.add(new FieldError(path(i, "key"), reason)));
    Optional<FieldType> type = type(field.type());
    if (type.isEmpty()) {
      errors.add(new FieldError(path(i, "type"), "must be one of " + List.of(FieldType.values())));
    } else if (before.isPresent() && before.get().type() != type.get()) {
      errors.add(new FieldError(path(i, "type"), LOCKED));
    }
    type.flatMap(t -> choicesError(t, field.choices()))
        .ifPresent(reason -> errors.add(new FieldError(path(i, "choices"), reason)));
    return errors;
  }

  private static Optional<String> keyError(
      FieldInput field, Optional<FieldDefinition> before, Set<String> keys) {
    String key = field.key();
    if (before.isPresent() && !before.get().key().equals(key)) {
      return Optional.of(LOCKED);
    }
    if (key == null || !KEY.matcher(key).matches()) {
      return Optional.of(SNAKE_CASE);
    }
    return keys.add(key) ? Optional.empty() : Optional.of(DUPLICATE_KEY);
  }

  private static Optional<String> choicesError(FieldType type, List<String> choices) {
    if (type != FieldType.CHOICE) {
      return choices.isEmpty() ? Optional.empty() : Optional.of(CHOICE_ONLY);
    }
    if (choices.isEmpty()) {
      return Optional.of(NEEDS_CHOICE);
    }
    Set<String> seen = new HashSet<>();
    boolean clean =
        choices.stream().allMatch(c -> c != null && !c.isBlank() && seen.add(c.strip()));
    return clean ? Optional.empty() : Optional.of(BAD_CHOICES);
  }

  /** The domain field for a checked input field. */
  static FieldDefinition definition(FieldInput field) {
    return new FieldDefinition(
        field.key(),
        field.label(),
        FieldType.valueOf(field.type()),
        field.isRequired(),
        field.choices().stream().map(String::strip).toList());
  }

  private static Optional<FieldType> type(String name) {
    for (FieldType type : FieldType.values()) {
      if (type.name().equals(name)) {
        return Optional.of(type);
      }
    }
    return Optional.empty();
  }

  private static String path(int index, String part) {
    return "fields[" + index + "]." + part;
  }
}
