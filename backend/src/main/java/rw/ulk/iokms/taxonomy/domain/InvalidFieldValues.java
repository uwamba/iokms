package rw.ulk.iokms.taxonomy.domain;

import java.util.List;
import rw.ulk.iokms.shared.domain.DomainException;
import rw.ulk.iokms.shared.domain.ErrorKind;

/** Thrown when field values break their type's rules; carries every error (HTTP 422, D6 §3). */
public final class InvalidFieldValues extends DomainException {

  private static final long serialVersionUID = 1L;

  @SuppressWarnings("serial") // List.copyOf returns a serializable list of serializable records
  private final List<FieldError> errors;

  public InvalidFieldValues(List<FieldError> errors) {
    super(ErrorKind.INVALID, "FIELD_INVALID", "Invalid field values: " + errors);
    this.errors = List.copyOf(errors);
  }

  /** All errors, in field order; unmodifiable. */
  public List<FieldError> errors() {
    return errors;
  }

  @Override
  public List<Detail> details() {
    return errors.stream().map(error -> new Detail(error.field(), error.reason())).toList();
  }
}
