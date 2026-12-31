package rw.ulk.iokms.trust.domain;

/** The five trust factors of spec D2 §5. */
public enum FactorKind {
  FRESHNESS,
  VERIFICATION,
  SOURCE_AUTHORITY,
  USAGE_FEEDBACK,
  COMPLETENESS
}
