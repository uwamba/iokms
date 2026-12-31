package rw.ulk.iokms.access.domain;

/**
 * How sensitive content is, and how far a user's clearance reaches (spec D2 §4).
 *
 * <p>The order is explicit in {@link #rank}, not taken from the order of the constants.
 */
public enum Classification {
  INTERNAL(1),
  CONFIDENTIAL(2),
  RESTRICTED(3);

  private final int rank;

  Classification(int rank) {
    this.rank = rank;
  }

  /** True when a user with the given clearance may read content of this classification. */
  public boolean isWithin(Classification clearance) {
    return rank <= clearance.rank;
  }
}
