package rw.ulk.iokms.trust.domain;

import java.util.Objects;

/**
 * One factor's part of a trust score.
 *
 * @param score from 0 (no trust) to 1 (full trust)
 * @param explanation plain words shown to users, e.g. "confirmed 30 days ago, cycle 180 days"
 */
public record FactorResult(FactorKind kind, double score, String explanation) {

  public FactorResult {
    Objects.requireNonNull(kind, "kind");
    if (!(score >= 0.0 && score <= 1.0)) {
      throw new IllegalArgumentException("score must be between 0 and 1: " + score);
    }
    if (explanation == null || explanation.isBlank()) {
      throw new IllegalArgumentException("explanation must not be blank");
    }
  }
}
