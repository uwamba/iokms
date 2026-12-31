package rw.ulk.iokms.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class Sha256Test {

  /** Reference values computed outside Java with {@code printf '...' | sha256sum}. */
  @Test
  void matchesKnownValues() {
    assertThat(Sha256.hex())
        .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    assertThat(Sha256.hex("Body", "system", "DB"))
        .isEqualTo("c23cf1d9aec346ebe4e6e22ccc5c10daceb5b5efa6ff9f35ef4759e21b2862a7");
  }

  @Test
  void anUnknownAlgorithmIsReportedClearly() {
    assertThatThrownBy(() -> Sha256.digest("NO-SUCH-HASH", "x"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("hash algorithm not available: NO-SUCH-HASH");
  }

  @Test
  void partsCannotRunTogether() {
    assertThat(Sha256.hex("ab", "c")).isNotEqualTo(Sha256.hex("a", "bc"));
    assertThat(Sha256.hex("a", "")).isNotEqualTo(Sha256.hex("a"));
  }
}
