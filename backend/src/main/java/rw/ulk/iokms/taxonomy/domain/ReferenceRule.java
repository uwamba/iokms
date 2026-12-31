package rw.ulk.iokms.taxonomy.domain;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * PERSON and FILE: the id of a user or of a stored file, at most {@value #MAX_LENGTH} characters
 * and without spaces. Whether it exists is checked by the use case, which can reach the data.
 */
final class ReferenceRule implements FieldRule {

  static final int MAX_LENGTH = 200;
  private static final Pattern NO_SPACES = Pattern.compile("\\S+");

  @Override
  public Optional<String> violation(FieldDefinition field, String value) {
    return value.length() <= MAX_LENGTH && NO_SPACES.matcher(value).matches()
        ? Optional.empty()
        : Optional.of("must be an id without spaces, at most " + MAX_LENGTH + " characters");
  }
}
