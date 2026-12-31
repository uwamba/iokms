package rw.ulk.iokms.ingestion.application;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import rw.ulk.iokms.ingestion.domain.Section;

/** Reads files (spec D3 §3: Tika). Only the worker parses; the API only detects the type. */
public interface DocumentParser {

  /**
   * The file's type, found from its content first and its name second, for example {@code
   * application/pdf}. A file named {@code .pdf} that is really a program is not a PDF.
   */
  String detect(InputStream content, String fileName) throws IOException;

  /**
   * The file's text as sections, with the headings found in it.
   *
   * @param maxChars more text than this refuses the file
   * @throws rw.ulk.iokms.jobs.application.JobRefused if the file is damaged, protected or too long
   */
  List<Section> parse(InputStream content, String fileName, int maxChars) throws IOException;
}
