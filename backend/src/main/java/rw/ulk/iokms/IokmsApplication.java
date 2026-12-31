package rw.ulk.iokms;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/** Entry point of the IOKMS application. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class IokmsApplication {

  public static void main(String[] args) {
    SpringApplication.run(IokmsApplication.class, args);
  }

  /** The one clock of the application, so tests can fix the time. */
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
