package rw.ulk.iokms.trust.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.trust.domain.TrustInputs;
import rw.ulk.iokms.trust.domain.TrustScore;
import rw.ulk.iokms.trust.domain.TrustScorer;

/**
 * Computes an item's trust score today, with every factor and its explanation (spec D2 §5). The
 * worker stores the value for ranking; the Assistant shows the factors next to each source.
 */
@Service
public class TrustAssessor {

  /** No votes or citations are recorded yet, so usage feedback stays neutral. */
  static final TrustInputs.Feedback NO_FEEDBACK = new TrustInputs.Feedback(0, 0, 0);

  private final TrustInputsSource source;
  private final Clock clock;
  private final TrustScorer scorer;

  public TrustAssessor(TrustInputsSource source, Clock clock, TrustSettings settings) {
    this.source = source;
    this.clock = clock;
    this.scorer = new TrustScorer(settings.weights());
  }

  /** Empty if the item does not exist. */
  public Optional<TrustScore> assess(ItemId item) {
    LocalDate today = LocalDate.now(clock);
    return source.facts(item).map(facts -> scorer.score(inputs(facts, today, clock)));
  }

  static TrustInputs inputs(TrustFacts facts, LocalDate today, Clock clock) {
    return new TrustInputs(
        today,
        new TrustInputs.Review(
            facts.status(),
            facts.confirmedAt().map(at -> LocalDate.ofInstant(at, clock.getZone())),
            facts.reviewCycleDays()),
        new TrustInputs.Source(facts.ownerIsApprover(), facts.ownerInItemDepartment()),
        NO_FEEDBACK,
        new TrustInputs.Completeness(facts.requiredFieldsFilled(), facts.requiredFieldsTotal()));
  }
}
