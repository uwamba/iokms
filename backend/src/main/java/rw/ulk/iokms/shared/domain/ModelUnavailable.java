package rw.ulk.iokms.shared.domain;

/**
 * The local model cannot be reached or gave no usable answer (spec D6: 503). The worker retries a
 * job that fails this way; the API asks the user to try again later.
 */
public final class ModelUnavailable extends DomainException {

  private static final long serialVersionUID = 1L;

  public static final String MESSAGE =
      "The language model is not available. Please try again later.";

  public ModelUnavailable(Throwable cause) {
    super(ErrorKind.UNAVAILABLE, "MODEL_UNAVAILABLE", MESSAGE, cause);
  }
}
