package rw.ulk.iokms.taxonomy.adapter.out.persistence;

import java.util.List;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldType;

/**
 * Stored form of a field definition inside {@code knowledge_type.field_schema} (jsonb).
 *
 * <p>Kept apart from the domain record, so renaming a domain member never breaks stored JSON.
 */
record FieldJson(String key, String label, FieldType type, boolean required, List<String> choices) {

  static FieldJson from(FieldDefinition field) {
    return new FieldJson(
        field.key(), field.label(), field.type(), field.required(), field.choices());
  }

  FieldDefinition toDomain() {
    return new FieldDefinition(key, label, type, required, choices);
  }
}
