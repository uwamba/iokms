package rw.ulk.iokms.knowledge.domain;

/** Final state: retired, still searchable by administrators. Accepts no action. */
record ArchivedState() implements ItemState {

  @Override
  public ItemStatus status() {
    return ItemStatus.ARCHIVED;
  }
}
