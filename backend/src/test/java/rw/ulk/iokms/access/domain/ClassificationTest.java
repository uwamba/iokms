package rw.ulk.iokms.access.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClassificationTest {

  @ParameterizedTest(name = "{0} within clearance {1}: {2}")
  @CsvSource({
    "INTERNAL,     INTERNAL,     true",
    "INTERNAL,     CONFIDENTIAL, true",
    "INTERNAL,     RESTRICTED,   true",
    "CONFIDENTIAL, INTERNAL,     false",
    "CONFIDENTIAL, CONFIDENTIAL, true",
    "CONFIDENTIAL, RESTRICTED,   true",
    "RESTRICTED,   INTERNAL,     false",
    "RESTRICTED,   CONFIDENTIAL, false",
    "RESTRICTED,   RESTRICTED,   true"
  })
  void contentIsReadableOnlyUpToTheClearance(
      Classification content, Classification clearance, boolean readable) {
    assertThat(content.isWithin(clearance)).isEqualTo(readable);
  }
}
