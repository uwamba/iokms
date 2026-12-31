package rw.ulk.iokms.trust.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import rw.ulk.iokms.trust.domain.TrustWeights;

/** The weight of each trust factor (spec D2 §5); an administrator can tune them. */
@ConfigurationProperties("iokms.trust")
public record TrustSettings(
    @DefaultValue("0.30") double freshness,
    @DefaultValue("0.25") double verification,
    @DefaultValue("0.15") double sourceAuthority,
    @DefaultValue("0.15") double usageFeedback,
    @DefaultValue("0.15") double completeness) {

  public TrustWeights weights() {
    return new TrustWeights(freshness, verification, sourceAuthority, usageFeedback, completeness);
  }
}
