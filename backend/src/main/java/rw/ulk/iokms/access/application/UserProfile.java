package rw.ulk.iokms.access.application;

import java.util.Objects;
import java.util.Optional;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/**
 * What the organization itself records about a user: department and clearance, set by an
 * administrator. The token does not carry them.
 *
 * @param departmentName the department's name, or empty text when none is assigned
 */
public record UserProfile(
    Optional<DepartmentId> department, String departmentName, Classification clearance) {

  public UserProfile {
    Objects.requireNonNull(department, "department");
    Objects.requireNonNull(clearance, "clearance");
    departmentName = departmentName == null ? "" : departmentName;
  }

  /** The profile a user gets at first sign-in: no department, lowest clearance. */
  public static UserProfile newcomer() {
    return new UserProfile(Optional.empty(), "", Classification.INTERNAL);
  }
}
