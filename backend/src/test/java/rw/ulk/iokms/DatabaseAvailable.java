package rw.ulk.iokms;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.DockerClientFactory;

/**
 * Runs an integration test when a database can be had: an existing one named by {@code
 * IOKMS_IT_DB_URL}, or a Testcontainers one when Docker is available. Otherwise the test is
 * reported as skipped, not failed.
 */
final class DatabaseAvailable implements ExecutionCondition {

  static final String URL_VARIABLE = "IOKMS_IT_DB_URL";

  static boolean externalDatabase() {
    String url = System.getenv(URL_VARIABLE);
    return url != null && !url.isBlank();
  }

  @Override
  public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
    if (externalDatabase()) {
      return ConditionEvaluationResult.enabled("using the database in " + URL_VARIABLE);
    }
    if (DockerClientFactory.instance().isDockerAvailable()) {
      return ConditionEvaluationResult.enabled("using a Testcontainers database");
    }
    return ConditionEvaluationResult.disabled(
        "no database: Docker is not available and " + URL_VARIABLE + " is not set");
  }
}
