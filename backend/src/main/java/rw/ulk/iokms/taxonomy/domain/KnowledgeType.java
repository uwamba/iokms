package rw.ulk.iokms.taxonomy.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A kind of knowledge a department defines, for example "Disaster recovery" (spec D2 §3).
 *
 * <p>Its fields are data, so a department adds a type without any code change. Use {@link #create}
 * for a new type; the constructor rebuilds a stored one and checks it just as strictly.
 *
 * @param reviewCycleDays days after publication before an item of this type is due for review
 * @param fields the fields in display order; unmodifiable
 */
public record KnowledgeType(
    KnowledgeTypeId id,
    DepartmentId departmentId,
    String name,
    int reviewCycleDays,
    List<FieldDefinition> fields) {

  public KnowledgeType {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(departmentId, "departmentId");
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("name must not be blank");
    }
    name = name.strip();
    if (reviewCycleDays <= 0) {
      throw new IllegalArgumentException("reviewCycleDays must be positive: " + reviewCycleDays);
    }
    fields = List.copyOf(Objects.requireNonNull(fields, "fields"));
    requireUniqueKeys(fields);
  }

  /** A new type with a new id. */
  public static KnowledgeType create(
      DepartmentId departmentId, String name, int reviewCycleDays, List<FieldDefinition> fields) {
    return new KnowledgeType(KnowledgeTypeId.newId(), departmentId, name, reviewCycleDays, fields);
  }

  public Optional<FieldDefinition> field(String key) {
    return fields.stream().filter(field -> field.key().equals(key)).findFirst();
  }

  private static void requireUniqueKeys(List<FieldDefinition> fields) {
    Set<String> keys = new HashSet<>();
    for (FieldDefinition field : fields) {
      if (!keys.add(field.key())) {
        throw new IllegalArgumentException("duplicate field key: " + field.key());
      }
    }
  }

  /** When an item of this type, approved or confirmed at {@code from}, is due for review again. */
  public Instant nextReviewAfter(Instant from) {
    return from.plus(Duration.ofDays(reviewCycleDays));
  }
}
