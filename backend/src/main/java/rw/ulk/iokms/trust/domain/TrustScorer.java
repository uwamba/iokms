package rw.ulk.iokms.trust.domain;

import java.util.List;
import java.util.Objects;

/**
 * Combines the five factors into one score: the weighted average of their scores (spec D2 §5).
 *
 * <p>Because it is an average, the result stays between 0 and 1 for any valid weights. The scorer
 * knows factors only through {@link TrustFactor}, so a factor can change without touching it.
 * Stateless and thread-safe.
 */
public final class TrustScorer {

  private final List<TrustFactor> factors =
      List.of(
          new FreshnessFactor(),
          new VerificationFactor(),
          new SourceAuthorityFactor(),
          new UsageFeedbackFactor(),
          new CompletenessFactor());

  private final TrustWeights weights;

  public TrustScorer(TrustWeights weights) {
    this.weights = Objects.requireNonNull(weights, "weights");
  }

  public TrustScore score(TrustInputs inputs) {
    Objects.requireNonNull(inputs, "inputs");
    List<FactorResult> results = factors.stream().map(f -> f.evaluate(inputs)).toList();
    double weighted = 0;
    for (FactorResult result : results) {
      weighted += weights.of(result.kind()) * result.score();
    }
    double value = Math.min(1.0, weighted / weights.total());
    return new TrustScore(value, TrustBadge.of(value), results);
  }
}
