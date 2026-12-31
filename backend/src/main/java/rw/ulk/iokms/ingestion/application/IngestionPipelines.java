package rw.ulk.iokms.ingestion.application;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The two pipelines of spec D3 §3: one for an item's text, one for its files. Each step says which
 * pipeline it belongs to ({@link TextStep}, {@link FileStep}, or both), so a new step needs no
 * change here.
 */
@Configuration
class IngestionPipelines {

  static final String TEXT = "textPipeline";
  static final String FILE = "filePipeline";

  @Bean(TEXT)
  IngestionPipeline textPipeline(List<TextStep> steps) {
    return new IngestionPipeline(List.copyOf(steps));
  }

  @Bean(FILE)
  IngestionPipeline filePipeline(List<FileStep> steps) {
    return new IngestionPipeline(List.copyOf(steps));
  }
}
