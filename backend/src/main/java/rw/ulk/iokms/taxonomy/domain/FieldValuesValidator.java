package rw.ulk.iokms.taxonomy.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Checks the field values of a knowledge version against its type before saving (spec D2 §3).
 *
 * <p>Each field type has its own {@link FieldRule}, so a new type needs a new rule class and one
 * line here, and no other change. Stateless and thread-safe.
 */
public final class FieldValuesValidator {

  private final Map<FieldType, FieldRule> rules;

  public FieldValuesValidator() {
    FieldRule reference = new ReferenceRule();
    rules =
        Map.of(
            FieldType.TEXT, new TextRule(),
            FieldType.NUMBER, new NumberRule(),
            FieldType.DATE, new DateRule(),
            FieldType.CHOICE, new ChoiceRule(),
            FieldType.PERSON, reference,
            FieldType.LINK, new LinkRule(),
            FieldType.FILE, reference);
  }

  /**
   * Accepts the values or throws with every problem found.
   *
   * @param values field key to value; missing and blank values count as not given
   * @throws InvalidFieldValues when at least one value breaks the type's rules
   */
  public void check(KnowledgeType type, Map<String, String> values) {
    List<FieldError> errors = errors(type, values);
    if (!errors.isEmpty()) {
      throw new InvalidFieldValues(errors);
    }
  }

  /** Returns every problem: defined fields in display order, then unknown keys sorted. */
  public List<FieldError> errors(KnowledgeType type, Map<String, String> values) {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(values, "values");
    List<FieldError> errors = new ArrayList<>();
    for (FieldDefinition field : type.fields()) {
      String value = values.get(field.key());
      if (value == null || value.isBlank()) {
        if (field.required()) {
          errors.add(new FieldError(field.key(), "is required"));
        }
      } else {
        rules
            .get(field.type())
            .violation(field, value)
            .ifPresent(reason -> errors.add(new FieldError(field.key(), reason)));
      }
    }
    values.keySet().stream()
        .filter(key -> type.field(key).isEmpty())
        .sorted()
        .forEach(key -> errors.add(new FieldError(key, "is not a field of " + type.name())));
    return errors;
  }
}
