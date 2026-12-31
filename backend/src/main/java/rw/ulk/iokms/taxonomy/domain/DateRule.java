package rw.ulk.iokms.taxonomy.domain;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/** DATE: an ISO date such as {@code 2026-11-12}; the frontend shows it in the user's format. */
final class DateRule implements FieldRule {

  @Override
  public Optional<String> violation(FieldDefinition field, String value) {
    try {
      LocalDate.parse(value.strip());
      return Optional.empty();
    } catch (DateTimeParseException e) {
      return Optional.of("must be a date like 2026-11-12");
    }
  }
}
