package rw.ulk.iokms.trust.domain;

/**
 * How much each factor counts, set by an administrator (spec D2 §5).
 *
 * <p>Weights are relative: the score divides by their total, so they need not add up to 1.
 */
public record TrustWeights(
    double freshness,
    double verification,
    double sourceAuthority,
    double usageFeedback,
    double completeness) {

  public TrustWeights {
    requireValid(freshness, "freshness");
    requireValid(verification, "verification");
    requireValid(sourceAuthority, "sourceAuthority");
    requireValid(usageFeedback, "usageFeedback");
    requireValid(completeness, "completeness");
    if (freshness + verification + sourceAuthority + usageFeedback + completeness <= 0) {
      throw new IllegalArgumentException("at least one weight must be above 0");
    }
  }

  /** The starting weights: freshness and verification count most. */
  public static TrustWeights defaults() {
    return new TrustWeights(0.30, 0.25, 0.15, 0.15, 0.15);
  }

  public double of(FactorKind kind) {
    return switch (kind) {
      case FRESHNESS -> freshness;
      case VERIFICATION -> verification;
      case SOURCE_AUTHORITY -> sourceAuthority;
      case USAGE_FEEDBACK -> usageFeedback;
      case COMPLETENESS -> completeness;
    };
  }

  public double total() {
    return freshness + verification + sourceAuthority + usageFeedback + completeness;
  }

  private static void requireValid(double weight, String name) {
    if (!Double.isFinite(weight) || weight < 0) {
      throw new IllegalArgumentException(name + " weight must be 0 or more: " + weight);
    }
  }
}
