package rw.ulk.iokms.ingestion.application;

import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.jobs.application.JobRefused;

/**
 * Step 3: checks the document is within limits before any work is spent on it (spec D8 §1: harmful
 * upload). A document over the limit can never pass, so the job is refused, not retried. Step 12b
 * adds the file type and size checks.
 */
@Component
public class ScreenStep implements TextStep, FileStep {

  private final IngestionSettings settings;

  public ScreenStep(IngestionSettings settings) {
    this.settings = settings;
  }

  @Override
  public StepName name() {
    return StepName.SCREEN;
  }

  @Override
  public void execute(IngestionContext context) {
    long length =
        context.sections().stream()
            .mapToLong(section -> section.heading().length() + section.text().length())
            .sum();
    if (length > settings.maxDocumentChars()) {
      throw new JobRefused(
          "The document has "
              + length
              + " characters; the limit is "
              + settings.maxDocumentChars());
    }
  }
}
