package rw.ulk.iokms.ingestion.adapter.out.embedding;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The embedding model, under {@code iokms.embedding} (spec D7 §2: the model is a setting).
 *
 * @param baseUrl the Ollama server, local to the organization
 * @param model the model's name, stored on every chunk
 * @param dimensions how many numbers each vector must have; the chunk column is vector(768)
 * @param timeout the longest wait for one batch, as a CPU can be slow
 */
@ConfigurationProperties("iokms.embedding")
public record EmbeddingSettings(
    @DefaultValue("http://localhost:11434") URI baseUrl,
    @DefaultValue("nomic-embed-text") String model,
    @DefaultValue("768") int dimensions,
    @DefaultValue("PT2M") Duration timeout) {}
