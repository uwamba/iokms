package rw.ulk.iokms.assistant.application;

import java.util.function.Consumer;
import rw.ulk.iokms.assistant.domain.Prompt;

/** The local language model (spec D1 §2: Ollama). Nothing is sent outside the organization. */
@FunctionalInterface
public interface ChatModel {

  /**
   * Asks the model and hands each piece of the answer to {@code tokens} as it arrives; returns once
   * the answer is complete.
   *
   * @throws rw.ulk.iokms.shared.domain.ModelUnavailable if the model cannot be reached or fails
   */
  void stream(Prompt prompt, Consumer<String> tokens);
}
