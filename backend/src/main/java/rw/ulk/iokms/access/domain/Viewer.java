package rw.ulk.iokms.access.domain;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/**
 * The signed-in person asking to see something: step 1 "Identify" of spec D2 §4.
 *
 * <p>Built from the Keycloak token; groups come from the directory, so access follows the
 * organization chart.
 *
 * @param department empty until an administrator assigns one; such a viewer matches no department
 * @param groups directory groups; may be empty
 */
public record Viewer(
    UserId userId,
    Optional<DepartmentId> department,
    Set<String> groups,
    Classification clearance) {

  public Viewer {
    Objects.requireNonNull(userId, "userId");
    Objects.requireNonNull(department, "department");
    Objects.requireNonNull(clearance, "clearance");
    groups = groups == null ? Set.of() : Set.copyOf(groups);
  }
}
