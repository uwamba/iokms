package rw.ulk.iokms.shared.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * SHA-256 over several text parts, as 64 lower-case hex characters.
 *
 * <p>Each part is written as {@code length:part}, so no two different lists of parts can produce
 * the same text to hash ("ab","c" differs from "a","bc"). Used by content hashes and the audit
 * chain.
 */
public final class Sha256 {

  /** Required on every Java platform, so it is always available. */
  private static final String ALGORITHM = "SHA-256";

  private Sha256() {}

  public static String hex(String... parts) {
    StringBuilder text = new StringBuilder();
    for (String part : parts) {
      text.append(part.length()).append(':').append(part);
    }
    return HexFormat.of().formatHex(digest(ALGORITHM, text.toString()));
  }

  /** Package-private so a test can check the error path with an unknown algorithm. */
  static byte[] digest(String algorithm, String text) {
    try {
      return MessageDigest.getInstance(algorithm).digest(text.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("hash algorithm not available: " + algorithm, e);
    }
  }
}
