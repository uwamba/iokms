package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ContentHasherTest {

  /** Reference values computed outside Java: {@code printf '4:Body6:system2:DB' | sha256sum}. */
  @Test
  void matchesKnownSha256Values() {
    assertThat(ContentHasher.hash("", Map.of()))
        .isEqualTo("ba768b331fd86cec803be04e56ab2b3d4c0e98ef4ee4fcd4e72ad7cce61a1d1f");
    assertThat(ContentHasher.hash("Body", Map.of("system", "DB")))
        .isEqualTo("c23cf1d9aec346ebe4e6e22ccc5c10daceb5b5efa6ff9f35ef4759e21b2862a7");
  }

  @Test
  void isStable() {
    assertThat(ContentHasher.hash("Body", Map.of("a", "1")))
        .isEqualTo(ContentHasher.hash("Body", Map.of("a", "1")));
  }

  @Test
  void ignoresTheOrderOfFields() {
    Map<String, String> ab = new LinkedHashMap<>();
    ab.put("a", "1");
    ab.put("b", "2");
    Map<String, String> ba = new LinkedHashMap<>();
    ba.put("b", "2");
    ba.put("a", "1");

    assertThat(ContentHasher.hash("Body", ab)).isEqualTo(ContentHasher.hash("Body", ba));
  }

  @Test
  void changesWhenContentOrAnyFieldChanges() {
    String base = ContentHasher.hash("Body", Map.of("a", "1"));

    assertThat(ContentHasher.hash("Body!", Map.of("a", "1"))).isNotEqualTo(base);
    assertThat(ContentHasher.hash("Body", Map.of("a", "2"))).isNotEqualTo(base);
    assertThat(ContentHasher.hash("Body", Map.of("b", "1"))).isNotEqualTo(base);
    assertThat(ContentHasher.hash("Body", Map.of())).isNotEqualTo(base);
  }

  @Test
  void partsCannotRunTogetherIntoTheSameText() {
    assertThat(ContentHasher.hash("ab", Map.of("c", "d")))
        .isNotEqualTo(ContentHasher.hash("a", Map.of("bc", "d")));
    assertThat(ContentHasher.hash("", Map.of("a", "bc")))
        .isNotEqualTo(ContentHasher.hash("", Map.of("ab", "c")));
  }
}
