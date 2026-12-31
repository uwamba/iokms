package rw.ulk.iokms.knowledge.domain;

/** Being written. Accepts: update draft, submit. */
record DraftState() implements ItemState {

  @Override
  public ItemStatus status() {
    return ItemStatus.DRAFT;
  }

  @Override
  public ItemState updateDraft() {
    return this;
  }

  @Override
  public ItemState submit() {
    return new InReviewState();
  }
}
