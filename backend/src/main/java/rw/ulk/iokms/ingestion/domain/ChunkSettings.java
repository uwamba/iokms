package rw.ulk.iokms.ingestion.domain;

/**
 * How documents are split (spec D7 §2: settings, not code).
 *
 * @param maxChars the longest chunk, in characters
 * @param overlapChars how much of a chunk's end is repeated at the start of the next one, so a
 *     sentence cut at a border is still found whole in one of them
 */
public record ChunkSettings(int maxChars, int overlapChars) {

  public static final int MIN_CHARS = 100;

  public ChunkSettings {
    if (maxChars < MIN_CHARS) {
      throw new IllegalArgumentException("maxChars must be at least 100: " + maxChars);
    }
    if (overlapChars < 0 || overlapChars * 2 >= maxChars) {
      throw new IllegalArgumentException(
          "overlapChars must be from 0 to less than half of maxChars: " + overlapChars);
    }
  }

  /** The longest heading kept at the start of a chunk, so the text keeps most of the room. */
  public int maxHeadingChars() {
    return maxChars / 4;
  }
}
