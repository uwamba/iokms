package rw.ulk.iokms.retrieval.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param candidates how many chunks each search returns before merging and ranking
 * @param passages how many passages reach the prompt (spec D7 §1: capped for the context window)
 */
@ConfigurationProperties("iokms.retrieval")
public record RetrievalSettings(
    @DefaultValue("20") int candidates, @DefaultValue("6") int passages) {

  public RetrievalSettings {
    if (passages <= 0 || candidates < passages) {
      throw new IllegalArgumentException(
          "need 0 < passages <= candidates: " + passages + ", " + candidates);
    }
  }
}
