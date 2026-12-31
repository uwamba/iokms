package rw.ulk.iokms.trust.domain;

/** The label shown next to an item: high, medium, or low; low also shows a warning. */
public enum TrustBadge {
  HIGH,
  MEDIUM,
  LOW;

  static final double HIGH_FROM = 0.75;
  static final double MEDIUM_FROM = 0.50;

  public static TrustBadge of(double score) {
    if (score >= HIGH_FROM) {
      return HIGH;
    }
    return score >= MEDIUM_FROM ? MEDIUM : LOW;
  }

  public boolean showsWarning() {
    return this == LOW;
  }
}
