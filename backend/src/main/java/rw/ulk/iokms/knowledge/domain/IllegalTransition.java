package rw.ulk.iokms.knowledge.domain;

import rw.ulk.iokms.shared.domain.DomainException;
import rw.ulk.iokms.shared.domain.ErrorKind;

/** Thrown when the current state refuses a lifecycle action (spec D3 §4; HTTP 409 in D6 §3). */
public final class IllegalTransition extends DomainException {

  private static final long serialVersionUID = 1L;

  private final ItemStatus from;
  private final LifecycleAction action;

  public IllegalTransition(ItemStatus from, LifecycleAction action) {
    super(
        ErrorKind.CONFLICT,
        "ILLEGAL_TRANSITION",
        "Action " + action + " is not allowed in state " + from);
    this.from = from;
    this.action = action;
  }

  public ItemStatus from() {
    return from;
  }

  public LifecycleAction action() {
    return action;
  }
}
