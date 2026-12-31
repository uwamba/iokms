package rw.ulk.iokms.ingestion.adapter.out.embedding;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Builds the Ollama client with the configured address and time limit. */
@Configuration(proxyBeanMethods = false)
class EmbeddingConfig {

  @Bean
  OllamaEmbedder ollamaEmbedder(RestClient.Builder builder, EmbeddingSettings settings) {
    RestClient http =
        builder
            .baseUrl(settings.baseUrl().toString())
            .requestFactory(
                ClientHttpRequestFactoryBuilder.detect()
                    .build(
                        ClientHttpRequestFactorySettings.defaults()
                            .withConnectTimeout(settings.timeout())
                            .withReadTimeout(settings.timeout())))
            .build();
    return new OllamaEmbedder(http, settings);
  }
}
