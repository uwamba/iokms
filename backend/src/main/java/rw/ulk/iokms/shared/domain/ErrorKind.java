package rw.ulk.iokms.shared.domain;

/**
 * What kind of rule a {@link DomainException} broke. The web adapter maps each kind to one HTTP
 * status (spec D6 §3), so it never needs to know a module's exception classes.
 */
public enum ErrorKind {
  /** The input breaks a rule, for example a field value of the wrong type (422). */
  INVALID,
  /** The thing does not exist, or the user may not know that it exists (404). */
  NOT_FOUND,
  /** The user is known but their role does not allow the action (403). */
  FORBIDDEN,
  /** The current state refuses the action, or someone else changed it first (409). */
  CONFLICT,
  /** The model or another dependency is down; trying again later may work (503). */
  UNAVAILABLE
}
