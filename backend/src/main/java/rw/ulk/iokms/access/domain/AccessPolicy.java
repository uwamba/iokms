package rw.ulk.iokms.access.domain;

import java.util.Objects;
import java.util.Set;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/**
 * Who may see an item (spec D2 §4). Each chunk of the item carries a copy of it (spec D5 §1).
 *
 * @param visibility who the item is meant for
 * @param classification how sensitive the item is
 * @param ownerDepartment the department the item belongs to
 * @param allowedGroups directory groups that may see it; only for {@link Visibility#GROUPS}
 */
public record AccessPolicy(
    Visibility visibility,
    Classification classification,
    DepartmentId ownerDepartment,
    Set<String> allowedGroups) {

  public AccessPolicy {
    Objects.requireNonNull(visibility, "visibility");
    Objects.requireNonNull(classification, "classification");
    Objects.requireNonNull(ownerDepartment, "ownerDepartment");
    allowedGroups = allowedGroups == null ? Set.of() : Set.copyOf(allowedGroups);
    if (visibility == Visibility.GROUPS && allowedGroups.isEmpty()) {
      throw new IllegalArgumentException("GROUPS visibility needs at least one allowed group");
    }
    if (visibility != Visibility.GROUPS && !allowedGroups.isEmpty()) {
      throw new IllegalArgumentException("only GROUPS visibility may list allowed groups");
    }
  }

  /** A policy without groups: {@link Visibility#ORGANIZATION} or {@link Visibility#DEPARTMENT}. */
  public static AccessPolicy of(
      Visibility visibility, Classification classification, DepartmentId ownerDepartment) {
    return new AccessPolicy(visibility, classification, ownerDepartment, Set.of());
  }

  /** A {@link Visibility#GROUPS} policy. */
  public static AccessPolicy forGroups(
      Classification classification, DepartmentId ownerDepartment, Set<String> allowedGroups) {
    return new AccessPolicy(Visibility.GROUPS, classification, ownerDepartment, allowedGroups);
  }
}
