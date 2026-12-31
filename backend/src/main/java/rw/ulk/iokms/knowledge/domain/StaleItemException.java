package rw.ulk.iokms.knowledge.domain;

import rw.ulk.iokms.shared.domain.DomainException;
import rw.ulk.iokms.shared.domain.ErrorKind;

/**
 * The item was changed by someone else after it was loaded, so this save would overwrite their
 * change (optimistic locking; HTTP 409 in spec D6 §3).
 */
public final class StaleItemException extends DomainException {

  private static final long serialVersionUID = 1L;

  public StaleItemException(ItemId id, long loadedRevision) {
    super(
        ErrorKind.CONFLICT,
        "STALE_REVISION",
        "Item "
            + id.value()
            + " was changed by someone else after revision "
            + loadedRevision
            + " was loaded");
  }
}
