package rw.ulk.iokms.ingestion.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads an item's own text into sections (spec D7 §2: "headings kept").
 *
 * <p>The first section is headed by the item's title and holds its field values, one per line, then
 * any text before the first heading. A Markdown heading line ({@code #} to {@code ######}) starts a
 * new section, headed "Title › Heading", so every chunk says which item it comes from. Control
 * characters other than line breaks and tabs are removed. Files go through Tika instead (Step 12b)
 * and give sections the same way.
 */
public final class TextSections {

  private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.+?)\\s*#*\\s*$");
  static final String SEPARATOR = " › ";
  private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}&&[^\\n\\t]]");

  private TextSections() {}

  public static List<Section> parse(String title, Map<String, String> fieldValues, String content) {
    List<Section> sections = new ArrayList<>();
    String itemTitle = clean(title).strip();
    String heading = itemTitle;
    StringBuilder text = new StringBuilder(fieldLines(fieldValues));
    for (String line : clean(content).split("\n", -1)) {
      Matcher match = HEADING.matcher(line);
      if (match.matches()) {
        sections.add(new Section(heading, text.toString()));
        heading = itemTitle + SEPARATOR + match.group(1);
        text.setLength(0);
      } else {
        text.append(line).append('\n');
      }
    }
    sections.add(new Section(heading, text.toString()));
    return withTitleSearchable(sections, itemTitle);
  }

  /**
   * Places sections read from a file under the item and the file: a heading becomes "Title › file"
   * or "Title › file › heading", so every chunk says where it comes from. Sections without text are
   * left out.
   *
   * @param parsed the file's sections, with the headings found in it (blank before the first one)
   */
  public static List<Section> fromFile(String title, String fileName, List<Section> parsed) {
    String base = clean(title).strip() + SEPARATOR + clean(fileName).strip();
    return parsed.stream()
        .map(section -> new Section(fileHeading(base, section.heading()), clean(section.text())))
        .filter(section -> !section.text().isBlank())
        .toList();
  }

  private static String fileHeading(String base, String heading) {
    String found = clean(heading).strip();
    return found.isEmpty() ? base : base + SEPARATOR + found;
  }

  /** "Recovery time hours: 4" for {@code recovery_time_hours=4}, sorted by key. */
  private static String fieldLines(Map<String, String> fieldValues) {
    StringBuilder lines = new StringBuilder();
    new TreeMap<>(fieldValues)
        .forEach((key, value) -> {
          if (value != null && !value.isBlank()) {
            lines.append(label(key)).append(": ").append(clean(value)).append('\n');
          }
        });
    return lines.append('\n').toString();
  }

  private static String label(String key) {
    String words = key.replace('_', ' ').strip();
    return words.isEmpty() ? key : Character.toUpperCase(words.charAt(0)) + words.substring(1);
  }

  /**
   * Keeps the sections that have text. If none has, the title alone becomes the text, so every
   * published item can be found by its title.
   */
  private static List<Section> withTitleSearchable(List<Section> sections, String title) {
    List<Section> withText = sections.stream().filter(s -> !s.text().isEmpty()).toList();
    return withText.isEmpty() ? List.of(new Section("", title)) : withText;
  }

  private static String clean(String text) {
    return CONTROL.matcher(text.replace("\r\n", "\n").replace('\r', '\n')).replaceAll("");
  }
}
