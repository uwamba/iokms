package rw.ulk.iokms.ingestion.application;

import java.util.Comparator;
import java.util.List;

/**
 * Runs the ingestion steps in the order of {@link rw.ulk.iokms.ingestion.domain.StepName} (spec D3
 * §3). It knows only the step interface. A failing step stops the run; the worker retries the job
 * or moves it to the dead-letter list.
 */
public final class IngestionPipeline {

  private final List<IngestionStep> steps;

  public IngestionPipeline(List<IngestionStep> steps) {
    List<IngestionStep> ordered =
        steps.stream().sorted(Comparator.comparing(IngestionStep::name)).toList();
    for (int i = 1; i < ordered.size(); i++) {
      if (ordered.get(i).name() == ordered.get(i - 1).name()) {
        throw new IllegalStateException("two steps named " + ordered.get(i).name());
      }
    }
    this.steps = ordered;
  }

  public void run(IngestionContext context) {
    for (IngestionStep step : steps) {
      if (context.finished()) {
        return;
      }
      context.reached(step.name());
      step.execute(context);
    }
  }
}
