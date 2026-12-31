package rw.ulk.iokms.access.domain;

import java.util.Collections;
import java.util.Objects;

/**
 * Decides whether a viewer may see an item: steps 2 and 3 of spec D2 §4, deny by default.
 *
 * <ol>
 *   <li>Match policy: the whole organization, the item's own department, or an allowed group.
 *   <li>Check level: the viewer's clearance must reach the item's classification.
 * </ol>
 *
 * <p>Step 4, "Filter query", applies the same rules inside the search SQL (Steps 7 and 14).
 * Stateless and thread-safe.
 */
public final class AccessPolicyEvaluator {

  public AccessDecision decide(Viewer viewer, AccessPolicy policy) {
    Objects.requireNonNull(viewer, "viewer");
    Objects.requireNonNull(policy, "policy");
    if (!matches(viewer, policy)) {
      return AccessDecision.NO_MATCH;
    }
    if (!policy.classification().isWithin(viewer.clearance())) {
      return AccessDecision.BELOW_CLEARANCE;
    }
    return AccessDecision.ALLOWED;
  }

  public boolean canSee(Viewer viewer, AccessPolicy policy) {
    return decide(viewer, policy).isAllowed();
  }

  private static boolean matches(Viewer viewer, AccessPolicy policy) {
    boolean ownDepartment =
        viewer.department().filter(policy.ownerDepartment()::equals).isPresent();
    return switch (policy.visibility()) {
      case ORGANIZATION -> true;
      case DEPARTMENT -> ownDepartment;
      case GROUPS ->
          ownDepartment || !Collections.disjoint(viewer.groups(), policy.allowedGroups());
    };
  }
}
