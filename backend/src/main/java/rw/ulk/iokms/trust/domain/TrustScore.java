package rw.ulk.iokms.trust.domain;

import java.util.List;
import java.util.Objects;

/**
 * An item's trust: the value used for ranking, its badge, and why it scored so (spec D2 §5).
 *
 * @param value from 0 to 1
 * @param factors each factor's score and explanation, in factor order; unmodifiable
 */
public record TrustScore(double value, TrustBadge badge, List<FactorResult> factors) {

  public TrustScore {
    if (!(value >= 0.0 && value <= 1.0)) {
      throw new IllegalArgumentException("value must be between 0 and 1: " + value);
    }
    Objects.requireNonNull(badge, "badge");
    factors = List.copyOf(factors);
  }
}
