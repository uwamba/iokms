package rw.ulk.iokms.ingestion.application;

import org.springframework.stereotype.Component;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.ingestion.domain.TextSections;
import rw.ulk.iokms.knowledge.application.PublishedContent;

/** Step 2: turns the title, field values and text into sections, keeping headings. */
@Component
public class ParseStep implements TextStep {

  @Override
  public StepName name() {
    return StepName.PARSE;
  }

  @Override
  public void execute(IngestionContext context) {
    PublishedContent content = context.requireContent();
    context.sections(TextSections.parse(content.title(), content.fieldValues(), content.content()));
  }
}
