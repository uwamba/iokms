package rw.ulk.iokms.knowledge.domain;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * An unchangeable snapshot of an item's content and field values (spec D2 §1).
 *
 * @param number 1 for the first version, then one more for each edit of a published item
 * @param content the body text; may be empty when the fields carry the knowledge
 * @param fieldValues field key to value; only given values, never blank; unmodifiable
 * @param contentHash SHA-256 of content and field values, see {@link ContentHasher}
 */
public record KnowledgeVersion(
    int number, String content, Map<String, String> fieldValues, String contentHash) {

  /** Number of the first version of every item. */
  public static final int FIRST_NUMBER = 1;

  public KnowledgeVersion {
    if (number < FIRST_NUMBER) {
      throw new IllegalArgumentException("version number must be at least 1: " + number);
    }
    Objects.requireNonNull(content, "content");
    fieldValues = Map.copyOf(fieldValues);
    if (contentHash == null || contentHash.isBlank()) {
      throw new IllegalArgumentException("contentHash must not be blank");
    }
  }

  /** Creates a version and computes its hash; blank or missing field values are left out. */
  public static KnowledgeVersion of(int number, String content, Map<String, String> fieldValues) {
    Objects.requireNonNull(content, "content");
    Map<String, String> given = withoutBlankValues(fieldValues);
    return new KnowledgeVersion(number, content, given, ContentHasher.hash(content, given));
  }

  private static Map<String, String> withoutBlankValues(Map<String, String> fieldValues) {
    return Objects.requireNonNull(fieldValues, "fieldValues").entrySet().stream()
        .filter(entry -> entry.getValue() != null && !entry.getValue().isBlank())
        .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
  }
}
