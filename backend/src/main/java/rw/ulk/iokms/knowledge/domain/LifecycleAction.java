package rw.ulk.iokms.knowledge.domain;

/**
 * The actions a knowledge item's state accepts or refuses: the seven moves of spec D3 §4, plus
 * {@link #UPDATE_DRAFT}, which changes the draft's content and stays in the draft state.
 */
public enum LifecycleAction {
  UPDATE_DRAFT,
  SUBMIT,
  APPROVE,
  SEND_BACK,
  EDIT,
  MARK_DUE,
  CONFIRM_VALID,
  RETIRE
}
