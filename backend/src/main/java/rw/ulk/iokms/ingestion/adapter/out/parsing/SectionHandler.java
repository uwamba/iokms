package rw.ulk.iokms.ingestion.adapter.out.parsing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;
import rw.ulk.iokms.ingestion.domain.Section;

/**
 * Collects Tika's XHTML into sections: {@code h1} to {@code h6} start a new section with that
 * heading, and paragraphs, list items, table rows and blocks end with a blank line, so the chunker
 * can cut between them. It stops the parse once the text is over the limit.
 */
// A new handler is made for every parse and dropped after it, and its text is capped at maxChars,
// so the builders cannot grow without limit
@SuppressWarnings("PMD.AvoidStringBufferField")
final class SectionHandler extends DefaultHandler {

  private static final Set<String> HEADINGS = Set.of("h1", "h2", "h3", "h4", "h5", "h6");
  private static final Set<String> BLOCKS = Set.of("p", "li", "tr", "div", "pre", "blockquote");
  private static final Set<String> CELLS = Set.of("td", "th");
  private static final String LINE_BREAK = "br";

  private final int maxChars;
  private final List<Section> sections = new ArrayList<>();
  private final StringBuilder text = new StringBuilder();
  private final StringBuilder headingText = new StringBuilder();
  private String heading = "";
  private boolean inHeading;
  private long seen;

  SectionHandler(int maxChars) {
    this.maxChars = maxChars;
  }

  @Override
  public void startElement(String uri, String localName, String qName, Attributes attributes) {
    if (HEADINGS.contains(name(localName, qName))) {
      endSection();
      inHeading = true;
      headingText.setLength(0);
    }
  }

  @Override
  public void endElement(String uri, String localName, String qName) {
    String name = name(localName, qName);
    if (HEADINGS.contains(name)) {
      heading = headingText.toString().replaceAll("\\s+", " ").strip();
      inHeading = false;
    } else if (BLOCKS.contains(name)) {
      text.append("\n\n");
    } else if (CELLS.contains(name)) {
      text.append(' ');
    } else if (LINE_BREAK.equals(name)) {
      text.append('\n');
    }
  }

  @Override
  public void characters(char[] chars, int start, int length) throws SAXException {
    seen += length;
    if (seen > maxChars) {
      throw new TooMuchText();
    }
    (inHeading ? headingText : text).append(chars, start, length);
  }

  /** The sections found, in order; those without text are left out. */
  List<Section> sections() {
    endSection();
    return List.copyOf(sections);
  }

  private void endSection() {
    if (!text.toString().isBlank()) {
      sections.add(new Section(heading, text.toString()));
    }
    text.setLength(0);
  }

  private static String name(String localName, String qName) {
    String name = localName == null || localName.isEmpty() ? qName : localName;
    return name.toLowerCase(Locale.ROOT);
  }

  /** Thrown to stop the parse when the file has more text than allowed. */
  static final class TooMuchText extends SAXException {
    private static final long serialVersionUID = 1L;

    TooMuchText() {
      super("too much text");
    }
  }
}
