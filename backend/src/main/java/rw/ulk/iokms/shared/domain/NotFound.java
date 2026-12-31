package rw.ulk.iokms.shared.domain;

/**
 * Thrown when something does not exist, or exists but is hidden from the user: both answer the
 * same, so a hidden item's existence is not revealed (spec D6 §3).
 */
public final class NotFound extends DomainException {

  private static final long serialVersionUID = 1L;

  /**
   * @param subject what was looked for, for example {@code "Item 3f2a…"}
   */
  public NotFound(String subject) {
    super(ErrorKind.NOT_FOUND, "NOT_FOUND", subject + " was not found");
  }
}
