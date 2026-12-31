package rw.ulk.iokms.ingestion.application;

import rw.ulk.iokms.ingestion.domain.StepName;

/**
 * One step of the ingestion pipeline (spec D3 §3). A new step, such as OCR for scanned files, is a
 * new class; the pipeline and the other steps stay as they are.
 *
 * <p>A job can run twice, so a step must be safe to repeat.
 */
public interface IngestionStep {

  StepName name();

  void execute(IngestionContext context);
}
