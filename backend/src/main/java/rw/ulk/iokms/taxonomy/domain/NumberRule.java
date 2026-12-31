package rw.ulk.iokms.taxonomy.domain;

import java.math.BigDecimal;
import java.util.Optional;

/** NUMBER: a decimal number such as {@code 4} or {@code 2.5}. */
final class NumberRule implements FieldRule {

  @Override
  public Optional<String> violation(FieldDefinition field, String value) {
    try {
      new BigDecimal(value.strip());
      return Optional.empty();
    } catch (NumberFormatException e) {
      return Optional.of("must be a number");
    }
  }
}
