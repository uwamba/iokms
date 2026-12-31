package rw.ulk.iokms.knowledge.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import rw.ulk.iokms.shared.domain.Sha256;

/**
 * Fingerprints the content and field values of a version with {@link Sha256}.
 *
 * <p>Fields are sorted by key, so map order does not change the result.
 */
final class ContentHasher {

  private ContentHasher() {}

  /** Returns the SHA-256 hash as 64 lower-case hex characters. */
  static String hash(String content, Map<String, String> fieldValues) {
    List<String> parts = new ArrayList<>();
    parts.add(content);
    new TreeMap<>(fieldValues)
        .forEach((key, value) -> {
          parts.add(key);
          parts.add(value);
        });
    return Sha256.hex(parts.toArray(String[]::new));
  }
}
