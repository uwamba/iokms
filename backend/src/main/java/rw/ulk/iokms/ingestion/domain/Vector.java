package rw.ulk.iokms.ingestion.domain;

import java.util.Arrays;
import java.util.Objects;

/**
 * An embedding: the numbers a model gives for one text. Copied in and out, so it cannot change.
 *
 * @param values the numbers
 */
public record Vector(float[] values) {

  public Vector {
    values = Objects.requireNonNull(values, "values").clone();
    if (values.length == 0) {
      throw new IllegalArgumentException("a vector needs at least one value");
    }
  }

  @Override
  public float[] values() {
    return values.clone();
  }

  public int dimensions() {
    return values.length;
  }

  /** The pgvector text form, for example {@code [0.1,0.2]}. */
  public String literal() {
    StringBuilder text = new StringBuilder("[");
    for (int i = 0; i < values.length; i++) {
      if (i > 0) {
        text.append(',');
      }
      text.append(values[i]);
    }
    return text.append(']').toString();
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Vector vector && Arrays.equals(values, vector.values);
  }

  @Override
  public int hashCode() {
    return Arrays.hashCode(values);
  }

  @Override
  public String toString() {
    return "Vector[" + values.length + " dimensions]";
  }
}
