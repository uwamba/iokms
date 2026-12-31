package rw.ulk.iokms.trust.domain;

/** Verification: approved and recently confirmed. Published 1, due for review 0.5, others 0. */
final class VerificationFactor implements TrustFactor {

  @Override
  public FactorKind kind() {
    return FactorKind.VERIFICATION;
  }

  @Override
  public FactorResult evaluate(TrustInputs inputs) {
    return switch (inputs.review().status()) {
      case PUBLISHED -> new FactorResult(kind(), 1.0, "approved and current");
      case DUE_FOR_REVIEW -> new FactorResult(kind(), 0.5, "approved, but due for review");
      case DRAFT, IN_REVIEW, ARCHIVED -> new FactorResult(kind(), 0.0, "not currently approved");
    };
  }
}
