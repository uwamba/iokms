package rw.ulk.iokms.taxonomy.domain;

import java.util.Optional;

/** TEXT: free text up to {@value #MAX_LENGTH} characters. */
final class TextRule implements FieldRule {

  static final int MAX_LENGTH = 5000;

  @Override
  public Optional<String> violation(FieldDefinition field, String value) {
    return value.length() > MAX_LENGTH
        ? Optional.of("must be at most " + MAX_LENGTH + " characters")
        : Optional.empty();
  }
}
