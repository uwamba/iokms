package rw.ulk.iokms;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.DockerClientFactory;

/**
 * Runs an integration test that needs Redis when one can be had: an existing one on the port in
 * {@code IOKMS_IT_REDIS_PORT}, or a Testcontainers one when Docker is available. Add it beside
 * {@link IntegrationTest}.
 */
public final class RedisAvailable implements ExecutionCondition {

  static final String PORT_VARIABLE = "IOKMS_IT_REDIS_PORT";

  static boolean externalRedis() {
    String port = System.getenv(PORT_VARIABLE);
    return port != null && !port.isBlank();
  }

  @Override
  public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
    if (externalRedis()) {
      return ConditionEvaluationResult.enabled("using the Redis on port in " + PORT_VARIABLE);
    }
    if (DockerClientFactory.instance().isDockerAvailable()) {
      return ConditionEvaluationResult.enabled("using a Testcontainers Redis");
    }
    return ConditionEvaluationResult.disabled(
        "no Redis: Docker is not available and " + PORT_VARIABLE + " is not set");
  }
}
