package rw.ulk.iokms.assistant.adapter.out.chat;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The local chat model.
 *
 * @param timeout the longest wait for the next piece of the answer
 * @param temperature low, so answers stay close to the passages
 * @param contextTokens the context window the model is asked to use
 */
@ConfigurationProperties("iokms.chat")
public record ChatSettings(
    @DefaultValue("http://localhost:11434") URI baseUrl,
    @DefaultValue("qwen2.5:3b") String model,
    @DefaultValue("PT5M") Duration timeout,
    @DefaultValue("0.1") double temperature,
    @DefaultValue("4096") int contextTokens) {

  public ChatSettings {
    Objects.requireNonNull(baseUrl, "baseUrl");
    Objects.requireNonNull(model, "model");
    Objects.requireNonNull(timeout, "timeout");
  }
}
