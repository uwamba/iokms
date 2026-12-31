package rw.ulk.iokms.knowledge.domain;

/** Waiting for a reviewer. Accepts: approve, send back. */
record InReviewState() implements ItemState {

  @Override
  public ItemStatus status() {
    return ItemStatus.IN_REVIEW;
  }

  @Override
  public ItemState approve() {
    return new PublishedState();
  }

  @Override
  public ItemState sendBack() {
    return new DraftState();
  }
}
