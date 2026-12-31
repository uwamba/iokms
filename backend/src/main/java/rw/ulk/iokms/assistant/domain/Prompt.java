package rw.ulk.iokms.assistant.domain;

import java.util.Objects;

/**
 * What the model is given (spec D7 §1).
 *
 * @param system the rules
 * @param user the passages, then the question
 */
public record Prompt(String system, String user) {

  public Prompt {
    Objects.requireNonNull(system, "system");
    Objects.requireNonNull(user, "user");
  }
}
