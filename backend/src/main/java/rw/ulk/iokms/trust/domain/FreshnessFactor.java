package rw.ulk.iokms.trust.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Freshness: age compared with the review cycle. Full trust while within the cycle, then falling in
 * a straight line to 0 at twice the cycle. Never confirmed scores 0.
 */
final class FreshnessFactor implements TrustFactor {

  @Override
  public FactorKind kind() {
    return FactorKind.FRESHNESS;
  }

  @Override
  public FactorResult evaluate(TrustInputs inputs) {
    Optional<LocalDate> confirmed = inputs.review().lastConfirmedOn();
    if (confirmed.isEmpty()) {
      return new FactorResult(kind(), 0.0, "never published or confirmed");
    }
    long age = ChronoUnit.DAYS.between(confirmed.get(), inputs.today());
    int cycle = inputs.review().reviewCycleDays();
    double overdue = Math.max(0, age - cycle);
    double score = Math.max(0.0, 1.0 - overdue / cycle);
    return new FactorResult(
        kind(), score, "confirmed " + age + " days ago; review cycle " + cycle + " days");
  }
}
