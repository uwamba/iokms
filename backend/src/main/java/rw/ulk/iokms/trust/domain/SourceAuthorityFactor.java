package rw.ulk.iokms.trust.domain;

/** Source authority: owner role and department fit. 0.5, plus 0.25 for each. */
final class SourceAuthorityFactor implements TrustFactor {

  private static final double BASE = 0.5;
  private static final double BONUS = 0.25;

  @Override
  public FactorKind kind() {
    return FactorKind.SOURCE_AUTHORITY;
  }

  @Override
  public FactorResult evaluate(TrustInputs inputs) {
    TrustInputs.Source source = inputs.source();
    double score = BASE;
    if (source.ownerIsApprover()) {
      score += BONUS;
    }
    if (source.ownerInItemDepartment()) {
      score += BONUS;
    }
    String explanation =
        "owner is "
            + (source.ownerIsApprover() ? "" : "not ")
            + "an approver, "
            + (source.ownerInItemDepartment() ? "" : "not ")
            + "in the item's department";
    return new FactorResult(kind(), score, explanation);
  }
}
