package rw.ulk.iokms.taxonomy.domain;

import java.util.Objects;
import java.util.UUID;

/** Identifier of a department. */
public record DepartmentId(UUID value) {

  public DepartmentId {
    Objects.requireNonNull(value, "value");
  }

  public static DepartmentId newId() {
    return new DepartmentId(UUID.randomUUID());
  }
}
