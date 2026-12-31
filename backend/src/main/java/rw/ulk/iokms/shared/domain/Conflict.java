package rw.ulk.iokms.shared.domain;

/** The request clashes with the current state of what it is about; the API answers 409. */
public final class Conflict extends DomainException {

  private static final long serialVersionUID = 1L;

  public Conflict(String code, String message) {
    super(ErrorKind.CONFLICT, code, message);
  }
}
