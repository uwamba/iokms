package rw.ulk.iokms.trust.domain;

/** One trust factor; each is its own class, so it can be added or tested alone (spec D2 §5). */
interface TrustFactor {

  FactorKind kind();

  FactorResult evaluate(TrustInputs inputs);
}
