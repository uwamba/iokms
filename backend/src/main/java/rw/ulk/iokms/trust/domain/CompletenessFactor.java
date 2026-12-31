package rw.ulk.iokms.trust.domain;

/** Completeness: share of the type's required fields that are filled in; 1 if there are none. */
final class CompletenessFactor implements TrustFactor {

  @Override
  public FactorKind kind() {
    return FactorKind.COMPLETENESS;
  }

  @Override
  public FactorResult evaluate(TrustInputs inputs) {
    TrustInputs.Completeness completeness = inputs.completeness();
    int total = completeness.requiredFieldsTotal();
    if (total == 0) {
      return new FactorResult(kind(), 1.0, "type has no required fields");
    }
    int filled = completeness.requiredFieldsFilled();
    return new FactorResult(
        kind(), (double) filled / total, filled + " of " + total + " required fields filled");
  }
}
