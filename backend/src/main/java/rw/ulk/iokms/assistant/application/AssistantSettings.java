package rw.ulk.iokms.assistant.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param maxQuestionChars the longest question accepted
 * @param passageBudgetChars how much passage text the prompt may hold, to fit the context window
 * @param excerptChars how much of a passage the source list shows
 */
@ConfigurationProperties("iokms.assistant")
public record AssistantSettings(
    @DefaultValue("1000") int maxQuestionChars,
    @DefaultValue("6000") int passageBudgetChars,
    @DefaultValue("300") int excerptChars) {

  public AssistantSettings {
    if (maxQuestionChars <= 0 || passageBudgetChars <= 0 || excerptChars <= 0) {
      throw new IllegalArgumentException("assistant limits must be positive");
    }
  }
}
