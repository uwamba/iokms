package rw.ulk.iokms.taxonomy.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A knowledge type as an administrator writes it, before it is checked. Values may be missing or
 * wrong; {@link TypeInputCheck} reports every problem with the path of the value at fault.
 *
 * @param fields in display order
 */
public record TypeInput(String name, Integer reviewCycleDays, List<FieldInput> fields) {

  public TypeInput {
    fields = fields == null ? List.of() : List.copyOf(fields);
  }

  /**
   * One field as written.
   *
   * @param type the name of a {@link rw.ulk.iokms.taxonomy.domain.FieldType}, checked later
   */
  public record FieldInput(
      String key, String label, String type, Boolean required, List<String> choices) {

    public FieldInput {
      // Not List.copyOf: a null choice must reach the check as an error, not fail here
      choices =
          choices == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(choices));
    }

    public boolean isRequired() {
      return Boolean.TRUE.equals(required);
    }
  }
}
