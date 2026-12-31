package rw.ulk.iokms.ingestion.adapter.out.parsing;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.apache.tika.exception.TikaException;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.springframework.stereotype.Component;
import org.xml.sax.SAXException;
import rw.ulk.iokms.ingestion.application.DocumentParser;
import rw.ulk.iokms.ingestion.domain.Section;
import rw.ulk.iokms.jobs.application.JobRefused;

/**
 * Reads files with Apache Tika (spec D3 §3), with only the parser modules for the accepted types on
 * the class path. Files inside a file, such as attachments in a PDF, are not opened.
 */
@Component
class TikaDocumentParser implements DocumentParser {

  static final String UNREADABLE = "The file could not be read: it may be damaged or protected";

  private final AutoDetectParser parser = new AutoDetectParser();

  @Override
  public String detect(InputStream content, String fileName) throws IOException {
    Metadata metadata = named(fileName);
    try (TikaInputStream stream = TikaInputStream.get(content)) {
      return parser.getDetector().detect(stream, metadata).getBaseType().toString();
    }
  }

  @Override
  public List<Section> parse(InputStream content, String fileName, int maxChars)
      throws IOException {
    SectionHandler handler = new SectionHandler(maxChars);
    try (TikaInputStream stream = TikaInputStream.get(content)) {
      parser.parse(stream, handler, named(fileName), new ParseContext());
    } catch (SAXException | TikaException e) {
      if (tooMuchText(e)) {
        throw new JobRefused("The file has more than " + maxChars + " characters of text", e);
      }
      throw new JobRefused(UNREADABLE, e);
    }
    return handler.sections();
  }

  private static boolean tooMuchText(Throwable error) {
    for (Throwable cause = error; cause != null; cause = cause.getCause()) {
      if (cause instanceof SectionHandler.TooMuchText) {
        return true;
      }
    }
    return false;
  }

  private static Metadata named(String fileName) {
    Metadata metadata = new Metadata();
    metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, fileName);
    return metadata;
  }
}
