package rw.ulk.iokms.knowledge.domain;

/** Review date reached (set by the nightly job). Accepts: confirm valid, retire. */
record DueForReviewState() implements ItemState {

  @Override
  public ItemStatus status() {
    return ItemStatus.DUE_FOR_REVIEW;
  }

  @Override
  public ItemState confirmValid() {
    return new PublishedState();
  }

  @Override
  public ItemState retire() {
    return new ArchivedState();
  }
}
