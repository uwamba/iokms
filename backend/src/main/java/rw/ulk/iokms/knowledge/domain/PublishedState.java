package rw.ulk.iokms.knowledge.domain;

/** Live and searchable. Accepts: edit (starts a new draft version), mark due, retire. */
record PublishedState() implements ItemState {

  @Override
  public ItemStatus status() {
    return ItemStatus.PUBLISHED;
  }

  @Override
  public ItemState edit() {
    return new DraftState();
  }

  @Override
  public ItemState markDue() {
    return new DueForReviewState();
  }

  @Override
  public ItemState retire() {
    return new ArchivedState();
  }
}
