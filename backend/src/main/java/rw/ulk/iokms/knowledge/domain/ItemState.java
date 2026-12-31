package rw.ulk.iokms.knowledge.domain;

/**
 * A lifecycle state of a knowledge item (State pattern, spec D3 §4).
 *
 * <p>Every action is refused by default. Each state overrides only the actions it accepts and
 * returns the next state, so adding a state or a rule never edits the other states.
 */
public sealed interface ItemState
    permits DraftState, InReviewState, PublishedState, DueForReviewState, ArchivedState {

  ItemStatus status();

  default ItemState updateDraft() {
    throw new IllegalTransition(status(), LifecycleAction.UPDATE_DRAFT);
  }

  default ItemState submit() {
    throw new IllegalTransition(status(), LifecycleAction.SUBMIT);
  }

  default ItemState approve() {
    throw new IllegalTransition(status(), LifecycleAction.APPROVE);
  }

  default ItemState sendBack() {
    throw new IllegalTransition(status(), LifecycleAction.SEND_BACK);
  }

  default ItemState edit() {
    throw new IllegalTransition(status(), LifecycleAction.EDIT);
  }

  default ItemState markDue() {
    throw new IllegalTransition(status(), LifecycleAction.MARK_DUE);
  }

  default ItemState confirmValid() {
    throw new IllegalTransition(status(), LifecycleAction.CONFIRM_VALID);
  }

  default ItemState retire() {
    throw new IllegalTransition(status(), LifecycleAction.RETIRE);
  }

  /** Rebuilds a state from its stored name. */
  static ItemState of(ItemStatus status) {
    return switch (status) {
      case DRAFT -> new DraftState();
      case IN_REVIEW -> new InReviewState();
      case PUBLISHED -> new PublishedState();
      case DUE_FOR_REVIEW -> new DueForReviewState();
      case ARCHIVED -> new ArchivedState();
    };
  }
}
