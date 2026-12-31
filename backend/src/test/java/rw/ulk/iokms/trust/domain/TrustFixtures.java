package rw.ulk.iokms.trust.domain;

import java.time.LocalDate;
import java.util.Optional;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/** Builds trust inputs for tests, with a fixed "today" so results never depend on the date. */
final class TrustFixtures {

  static final LocalDate TODAY = LocalDate.of(2026, 12, 19);
  static final int CYCLE = 100;

  static final TrustInputs.Source TRUSTED_SOURCE = new TrustInputs.Source(true, true);
  static final TrustInputs.Feedback NO_FEEDBACK = new TrustInputs.Feedback(0, 0, 0);
  static final TrustInputs.Completeness COMPLETE = new TrustInputs.Completeness(3, 3);

  private TrustFixtures() {}

  /** Published and confirmed the given number of days before {@link #TODAY}. */
  static TrustInputs.Review confirmedDaysAgo(long days) {
    return new TrustInputs.Review(ItemStatus.PUBLISHED, Optional.of(TODAY.minusDays(days)), CYCLE);
  }

  static TrustInputs.Review neverConfirmed(ItemStatus status) {
    return new TrustInputs.Review(status, Optional.empty(), CYCLE);
  }

  static TrustInputs withReview(TrustInputs.Review review) {
    return new TrustInputs(TODAY, review, TRUSTED_SOURCE, NO_FEEDBACK, COMPLETE);
  }

  static TrustInputs withSource(TrustInputs.Source source) {
    return new TrustInputs(TODAY, confirmedDaysAgo(0), source, NO_FEEDBACK, COMPLETE);
  }

  static TrustInputs withFeedback(TrustInputs.Feedback feedback) {
    return new TrustInputs(TODAY, confirmedDaysAgo(0), TRUSTED_SOURCE, feedback, COMPLETE);
  }

  static TrustInputs withCompleteness(TrustInputs.Completeness completeness) {
    return new TrustInputs(TODAY, confirmedDaysAgo(0), TRUSTED_SOURCE, NO_FEEDBACK, completeness);
  }
}
