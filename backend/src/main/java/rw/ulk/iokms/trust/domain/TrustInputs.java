package rw.ulk.iokms.trust.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/**
 * Everything the trust factors read about one item, grouped by kind of evidence.
 *
 * @param today the day the score is computed for; passed in so scores are repeatable
 */
public record TrustInputs(
    LocalDate today, Review review, Source source, Feedback feedback, Completeness completeness) {

  public TrustInputs {
    Objects.requireNonNull(today, "today");
    Objects.requireNonNull(review, "review");
    Objects.requireNonNull(source, "source");
    Objects.requireNonNull(feedback, "feedback");
    Objects.requireNonNull(completeness, "completeness");
  }

  /**
   * Review history, read by freshness and verification.
   *
   * @param lastConfirmedOn the day it was last published or confirmed valid; empty if never
   */
  public record Review(
      ItemStatus status, Optional<LocalDate> lastConfirmedOn, int reviewCycleDays) {

    public Review {
      Objects.requireNonNull(status, "status");
      Objects.requireNonNull(lastConfirmedOn, "lastConfirmedOn");
      if (reviewCycleDays <= 0) {
        throw new IllegalArgumentException("reviewCycleDays must be positive: " + reviewCycleDays);
      }
    }
  }

  /** Who stands behind the item, read by source authority. */
  public record Source(boolean ownerIsApprover, boolean ownerInItemDepartment) {}

  /** How readers used the item, read by usage feedback. */
  public record Feedback(int helpfulVotes, int unhelpfulVotes, int citations) {

    public Feedback {
      if (helpfulVotes < 0 || unhelpfulVotes < 0 || citations < 0) {
        throw new IllegalArgumentException("feedback counts must not be negative");
      }
    }
  }

  /** How much of the type's required data is filled in, read by completeness. */
  public record Completeness(int requiredFieldsFilled, int requiredFieldsTotal) {

    public Completeness {
      if (requiredFieldsFilled < 0 || requiredFieldsFilled > requiredFieldsTotal) {
        throw new IllegalArgumentException(
            "requiredFieldsFilled must be between 0 and requiredFieldsTotal");
      }
    }
  }
}
