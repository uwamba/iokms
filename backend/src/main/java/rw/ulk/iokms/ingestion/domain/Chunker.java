package rw.ulk.iokms.ingestion.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Splits sections into chunks (spec D7 §2): by heading, then by paragraph, then by size.
 *
 * <p>Paragraphs of a section are packed together up to {@link ChunkSettings#maxChars()}. The next
 * chunk of the same section starts with the end of the one before ({@link
 * ChunkSettings#overlapChars()}), cut at a word border. A paragraph longer than a chunk is cut into
 * windows that overlap the same way. Every chunk starts with its section heading, so a chunk read
 * alone still says what it is about. No chunk is longer than the maximum.
 */
public final class Chunker {

  private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");
  private static final String GAP = "\n\n";

  private final ChunkSettings settings;

  public Chunker(ChunkSettings settings) {
    this.settings = Objects.requireNonNull(settings, "settings");
  }

  /** The chunks of the sections, numbered from 0 in document order. */
  public List<Chunk> split(List<Section> sections) {
    List<Chunk> chunks = new ArrayList<>();
    for (Section section : sections) {
      String prefix = prefix(section.heading());
      for (String piece : pack(paragraphs(section.text()), settings.maxChars() - prefix.length())) {
        chunks.add(new Chunk(chunks.size(), prefix + piece));
      }
    }
    return List.copyOf(chunks);
  }

  private String prefix(String heading) {
    if (heading.isEmpty()) {
      return "";
    }
    String kept =
        heading.length() > settings.maxHeadingChars()
            ? heading.substring(0, settings.maxHeadingChars()).strip()
            : heading;
    return kept + GAP;
  }

  private static List<String> paragraphs(String text) {
    return Arrays.stream(PARAGRAPH_BREAK.split(text))
        .map(String::strip)
        .filter(paragraph -> !paragraph.isEmpty())
        .toList();
  }

  /** Packs whole paragraphs into pieces of at most {@code room} characters. */
  private List<String> pack(List<String> paragraphs, int room) {
    List<String> pieces = new ArrayList<>();
    String current = "";
    for (String paragraph : paragraphs) {
      if (paragraph.length() > room) {
        addIfAny(pieces, current);
        List<String> windows = windows(paragraph, room);
        pieces.addAll(windows.subList(0, windows.size() - 1));
        current = windows.get(windows.size() - 1);
      } else if (current.isEmpty()) {
        current = paragraph;
      } else if (current.length() + GAP.length() + paragraph.length() <= room) {
        current = String.join(GAP, current, paragraph);
      } else {
        pieces.add(current);
        current = withOverlap(current, paragraph, room);
      }
    }
    addIfAny(pieces, current);
    return pieces;
  }

  /** The next piece: the end of the previous one, then the paragraph, if both fit. */
  private String withOverlap(String previous, String paragraph, int room) {
    String overlap = tail(previous);
    if (overlap.isEmpty() || overlap.length() + GAP.length() + paragraph.length() > room) {
      return paragraph;
    }
    return overlap + GAP + paragraph;
  }

  /** Cuts a long paragraph into overlapping windows, at word borders where there is one. */
  private List<String> windows(String paragraph, int room) {
    List<String> windows = new ArrayList<>();
    int start = 0;
    while (true) {
      int end = Math.min(paragraph.length(), start + room);
      if (end < paragraph.length()) {
        end = wordEnd(paragraph, start + settings.overlapChars() + 1, end);
      }
      windows.add(paragraph.substring(start, end).strip());
      if (end == paragraph.length()) {
        return windows;
      }
      start = wordStart(paragraph, end - settings.overlapChars(), end);
    }
  }

  /** The last word border in (from, to], or {@code to} when the text has none there. */
  private static int wordEnd(String text, int from, int to) {
    for (int i = to; i > from; i--) {
      if (Character.isWhitespace(text.charAt(i))) {
        return i;
      }
    }
    return to;
  }

  /** The first word start in [from, to), or {@code from} when the text has no border there. */
  private static int wordStart(String text, int from, int to) {
    for (int i = from; i < to; i++) {
      if (Character.isWhitespace(text.charAt(i))) {
        return i + 1;
      }
    }
    return from;
  }

  /** The last {@code overlapChars} of the text, starting at a word. */
  private String tail(String text) {
    int from = text.length() - settings.overlapChars();
    if (settings.overlapChars() == 0) {
      return "";
    }
    if (from <= 0) {
      return text;
    }
    return text.substring(wordStart(text, from, text.length())).strip();
  }

  private static void addIfAny(List<String> pieces, String piece) {
    if (!piece.isEmpty()) {
      pieces.add(piece);
    }
  }
}
