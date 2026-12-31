package rw.ulk.iokms.ingestion.application;

import java.util.List;
import rw.ulk.iokms.ingestion.domain.Vector;

/** The local embedding model (spec D1 §2: Ollama), behind a port so it can be replaced. */
public interface Embedder {

  /** The model's name, stored on every chunk: vectors of different models cannot be compared. */
  String model();

  /** One vector per text, in the same order. */
  List<Vector> embed(List<String> texts);
}
