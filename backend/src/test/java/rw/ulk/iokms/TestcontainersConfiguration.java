package rw.ulk.iokms;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A real PostgreSQL with the pgvector extension and a real Redis, as in production (spec D5 §4).
 *
 * <p>By default a Testcontainers one; when {@code IOKMS_IT_DB_URL} is set (see {@code
 * scripts/it-db.sh}), that existing database instead. Spring caches the test context, so every
 * integration test shares one database.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  static final DockerImageName PGVECTOR =
      DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres");

  static final DockerImageName REDIS = DockerImageName.parse("redis:8.0");

  @Bean
  @ServiceConnection
  @Conditional(NoExternalDatabase.class)
  PostgreSQLContainer<?> postgres() {
    return new PostgreSQLContainer<>(PGVECTOR);
  }

  @Bean
  @Conditional(ExternalDatabase.class)
  DynamicPropertyRegistrar externalDatabase() {
    return registry -> {
      registry.add("spring.datasource.url", () -> System.getenv(DatabaseAvailable.URL_VARIABLE));
      registry.add("spring.datasource.username", () -> env("IOKMS_IT_DB_USER", "iokms"));
      registry.add("spring.datasource.password", () -> env("IOKMS_IT_DB_PASSWORD", "iokms"));
    };
  }

  @Bean
  @ServiceConnection(name = "redis")
  @Conditional(NoExternalRedis.class)
  GenericContainer<?> redis() {
    return new GenericContainer<>(REDIS).withExposedPorts(6379);
  }

  @Bean
  @Conditional(ExternalRedis.class)
  DynamicPropertyRegistrar externalRedis() {
    return registry -> {
      registry.add("spring.data.redis.host", () -> env("IOKMS_IT_REDIS_HOST", "127.0.0.1"));
      registry.add("spring.data.redis.port", () -> System.getenv(RedisAvailable.PORT_VARIABLE));
      registry.add("spring.data.redis.database", () -> env("IOKMS_IT_REDIS_DATABASE", "15"));
    };
  }

  /** Uploaded files go under {@code target/}, never into the dev folder. */
  @Bean
  DynamicPropertyRegistrar filesFolder() {
    return registry -> registry.add("iokms.files.root", () -> "target/it-files");
  }

  private static String env(String name, String fallback) {
    String value = System.getenv(name);
    return value == null || value.isBlank() ? fallback : value;
  }

  static final class ExternalDatabase implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      return DatabaseAvailable.externalDatabase();
    }
  }

  static final class NoExternalDatabase implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      return !DatabaseAvailable.externalDatabase();
    }
  }

  static final class ExternalRedis implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      return RedisAvailable.externalRedis();
    }
  }

  static final class NoExternalRedis implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
      return !RedisAvailable.externalRedis();
    }
  }
}
