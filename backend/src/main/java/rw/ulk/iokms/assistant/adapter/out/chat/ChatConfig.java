package rw.ulk.iokms.assistant.adapter.out.chat;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** The HTTP client for the chat model, with its own, longer timeout than embedding. */
@Configuration(proxyBeanMethods = false)
class ChatConfig {

  @Bean
  OllamaChatModel ollamaChatModel(
      RestClient.Builder builder, ObjectMapper json, ChatSettings settings) {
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
    ObjectMapper lenient =
        json.copy().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    return new OllamaChatModel(http, lenient, settings);
  }
}
