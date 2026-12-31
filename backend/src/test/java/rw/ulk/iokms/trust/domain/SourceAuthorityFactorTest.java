package rw.ulk.iokms.trust.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static rw.ulk.iokms.trust.domain.TrustFixtures.withSource;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SourceAuthorityFactorTest {

  private final SourceAuthorityFactor factor = new SourceAuthorityFactor();

  @ParameterizedTest(name = "approver={0}, in department={1}: {2}")
  @CsvSource({
    "true,  true,  1.00, 'owner is an approver, in the item''s department'",
    "true,  false, 0.75, 'owner is an approver, not in the item''s department'",
    "false, true,  0.75, 'owner is not an approver, in the item''s department'",
    "false, false, 0.50, 'owner is not an approver, not in the item''s department'"
  })
  void startsAtHalfAndAddsAQuarterForRoleAndForDepartment(
      boolean approver, boolean inDepartment, double expected, String explanation) {
    FactorResult result =
        factor.evaluate(withSource(new TrustInputs.Source(approver, inDepartment)));

    assertThat(result.kind()).isEqualTo(FactorKind.SOURCE_AUTHORITY);
    assertThat(result.score()).isEqualTo(expected);
    assertThat(result.explanation()).isEqualTo(explanation);
  }
}
