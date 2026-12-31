package rw.ulk.iokms.access.domain;

/**
 * The outcome of an access check, with the reason for a denial (for audit and tests).
 *
 * <p>Users never see the reason: a denied item gets the same 404 as a missing one (spec D6 §3).
 */
public enum AccessDecision {
  ALLOWED,
  /** The viewer is outside the policy's department and groups. */
  NO_MATCH,
  /** The viewer matches, but the clearance is below the item's classification. */
  BELOW_CLEARANCE;

  public boolean isAllowed() {
    return this == ALLOWED;
  }
}
