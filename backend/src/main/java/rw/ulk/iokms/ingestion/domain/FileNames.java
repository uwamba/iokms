package rw.ulk.iokms.ingestion.domain;

import java.util.regex.Pattern;

/** File names a user sent, made safe to show and to use in a storage key. */
public final class FileNames {

  /** The longest name kept. */
  public static final int MAX_LENGTH = 120;

  private static final String FALLBACK = "file";
  private static final Pattern UNSAFE = Pattern.compile("[^A-Za-z0-9._ -]");
  private static final Pattern SPACES = Pattern.compile("\\s+");

  private FileNames() {}

  /**
   * The last part of the name, with any folder path dropped, unsafe characters replaced by "_",
   * leading dots removed and the length limited. Never empty.
   */
  public static String safe(String name) {
    if (name == null) {
      return FALLBACK;
    }
    String last = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
    String cleaned = SPACES.matcher(UNSAFE.matcher(last).replaceAll("_")).replaceAll(" ").strip();
    while (cleaned.startsWith(".")) {
      cleaned = cleaned.substring(1);
    }
    if (cleaned.length() > MAX_LENGTH) {
      cleaned = cleaned.substring(cleaned.length() - MAX_LENGTH).strip();
    }
    return cleaned.isEmpty() ? FALLBACK : cleaned;
  }
}
