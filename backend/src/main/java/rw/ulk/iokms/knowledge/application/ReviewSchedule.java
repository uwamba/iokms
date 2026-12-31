package rw.ulk.iokms.knowledge.application;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/**
 * When reviews happen: the current time, and the next review date from the item type's review cycle
 * (spec D2 §2). The nightly job of Step 12 uses the same rule.
 */
@Component
public class ReviewSchedule {

  private final KnowledgeTypeRepository types;
  private final Clock clock;

  public ReviewSchedule(KnowledgeTypeRepository types, Clock clock) {
    this.types = types;
    this.clock = clock;
  }

  public Instant now() {
    return clock.instant();
  }

  /** When an item of the type, approved at {@code decidedAt}, is due for review again. */
  public Instant nextReview(KnowledgeTypeId type, Instant decidedAt) {
    return types
        .findById(type)
        .orElseThrow(() -> new IllegalStateException("unknown type " + type.value()))
        .nextReviewAfter(decidedAt);
  }
}
