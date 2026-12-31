package rw.ulk.iokms.shared.domain;

import java.io.Serializable;
import java.util.List;

/**
 * Base class for every broken domain rule, for example a refused lifecycle move.
 *
 * <p>It is unchecked so that domain methods stay free of {@code throws} clauses. Each subclass
 * states its {@link ErrorKind} and a stable {@code code} (for example {@code FIELD_INVALID}); the
 * web adapter turns these into the error body of spec D6 §3.
 */
public abstract class DomainException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final ErrorKind kind;
  private final String code;

  /** Subclasses pass constants for {@code kind} and {@code code}. */
  protected DomainException(ErrorKind kind, String code, String message) {
    super(message);
    this.kind = kind;
    this.code = code;
  }

  /**
   * @param cause what went wrong underneath, kept for the log; never shown to the user
   */
  protected DomainException(ErrorKind kind, String code, String message, Throwable cause) {
    super(message, cause);
    this.kind = kind;
    this.code = code;
  }

  public ErrorKind kind() {
    return kind;
  }

  /** Stable, upper-case name of the error for clients, for example {@code STALE_REVISION}. */
  public String code() {
    return code;
  }

  /** The problem with each field, when the error concerns input; empty otherwise. */
  public List<Detail> details() {
    return List.of();
  }

  /** One field and what is wrong with it. */
  public record Detail(String field, String reason) implements Serializable {}
}
