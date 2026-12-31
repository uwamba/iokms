package rw.ulk.iokms.taxonomy.domain;

import java.util.Optional;

/** Checks one value against the rules of its field type (Strategy). */
@FunctionalInterface
interface FieldRule {

  /**
   * Returns why the value is invalid, or empty when it is valid.
   *
   * @param value never blank: missing and empty values are handled by the validator
   */
  Optional<String> violation(FieldDefinition field, String value);
}
