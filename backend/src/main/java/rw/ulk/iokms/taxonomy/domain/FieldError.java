package rw.ulk.iokms.taxonomy.domain;

import java.io.Serializable;

/**
 * One problem with one field value; becomes an entry of the error body's details (spec D6 §3).
 *
 * @param field the field key
 * @param reason plain words, e.g. "must be a number"
 */
public record FieldError(String field, String reason) implements Serializable {

  @Override
  public String toString() {
    return field + " " + reason;
  }
}
