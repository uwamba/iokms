package rw.ulk.iokms.shared.domain;

/** Thrown when the user's role does not allow an action, for example approving without reviewer. */
public final class Forbidden extends DomainException {

  private static final long serialVersionUID = 1L;

  public Forbidden(String message) {
    super(ErrorKind.FORBIDDEN, "FORBIDDEN", message);
  }
}
