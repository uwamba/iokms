package rw.ulk.iokms.ingestion.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.AllowedFiles;
import rw.ulk.iokms.ingestion.domain.Section;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.ingestion.domain.TextSections;
import rw.ulk.iokms.jobs.application.JobRefused;

/**
 * Step 2 for a file: checks its type again from the stored content, then reads its text with
 * headings (spec D3 §3). The worker trusts nothing the API checked: a file can change on the file
 * server. A file that cannot be read is refused, not retried; a file server that cannot be reached
 * is retried.
 */
@Component
public class FileParseStep implements FileStep {

  private final FileStore store;
  private final DocumentParser parser;
  private final IngestionSettings settings;

  public FileParseStep(FileStore store, DocumentParser parser, IngestionSettings settings) {
    this.store = store;
    this.parser = parser;
    this.settings = settings;
  }

  @Override
  public StepName name() {
    return StepName.PARSE;
  }

  @Override
  public void execute(IngestionContext context) {
    StoredFile file = context.requireFile();
    try {
      String type;
      try (InputStream content = store.open(file.key())) {
        type = parser.detect(content, file.fileName());
      }
      if (!AllowedFiles.allows(type)) {
        throw new JobRefused("The file must be a " + AllowedFiles.ACCEPTED + " file");
      }
      List<Section> parsed;
      try (InputStream content = store.open(file.key())) {
        parsed = parser.parse(content, file.fileName(), settings.maxDocumentChars());
      }
      List<Section> sections =
          TextSections.fromFile(context.requireFacts().title(), file.fileName(), parsed);
      if (sections.isEmpty()) {
        throw new JobRefused(
            "No text was found in the file. Scanned pages without a text layer cannot be read.");
      }
      context.sections(sections);
    } catch (IOException e) {
      throw new UncheckedIOException("could not read " + file.key(), e);
    }
  }
}
