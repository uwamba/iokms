package rw.ulk.iokms.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class KnowledgeVersionTest {

  @Test
  void ofComputesTheHashOfContentAndFields() {
    KnowledgeVersion version = KnowledgeVersion.of(1, "Body", Map.of("system", "DB"));

    assertThat(version.number()).isEqualTo(1);
    assertThat(version.content()).isEqualTo("Body");
    assertThat(version.contentHash())
        .isEqualTo(ContentHasher.hash("Body", Map.of("system", "DB")))
        .hasSize(64);
  }

  @Test
  void leavesOutBlankAndMissingFieldValues() {
    Map<String, String> values = new HashMap<>();
    values.put("system", "DB");
    values.put("owner", "  ");
    values.put("tested", null);

    KnowledgeVersion version = KnowledgeVersion.of(1, "Body", values);

    assertThat(version.fieldValues()).containsExactly(Map.entry("system", "DB"));
    assertThat(version.contentHash()).isEqualTo(ContentHasher.hash("Body", Map.of("system", "DB")));
  }

  @Test
  void fieldValuesCannotBeChangedFromOutside() {
    Map<String, String> values = new HashMap<>(Map.of("system", "DB"));
    KnowledgeVersion version = new KnowledgeVersion(1, "Body", values, "hash");

    values.put("system", "changed");

    assertThat(version.fieldValues()).containsEntry("system", "DB");
    assertThatThrownBy(() -> version.fieldValues().put("x", "y"))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void rejectsANumberBelowOne(int number) {
    assertThatThrownBy(() -> KnowledgeVersion.of(number, "Body", Map.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("version number must be at least 1: " + number);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = " ")
  void rejectsABlankHash(String hash) {
    assertThatThrownBy(() -> new KnowledgeVersion(1, "Body", Map.of(), hash))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("contentHash must not be blank");
  }

  @Test
  void rejectsMissingContentOrFields() {
    assertThatThrownBy(() -> KnowledgeVersion.of(1, null, Map.of()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> KnowledgeVersion.of(1, "Body", null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void acceptsEmptyContentWhenTheFieldsCarryTheKnowledge() {
    assertThat(KnowledgeVersion.of(1, "", Map.of("system", "DB")).content()).isEmpty();
  }
}
