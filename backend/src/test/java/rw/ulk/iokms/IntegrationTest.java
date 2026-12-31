package rw.ulk.iokms;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Marks an integration test: the whole application against a real PostgreSQL + pgvector.
 *
 * <p>The database is a Testcontainers one, or the one in {@code IOKMS_IT_DB_URL}; with neither the
 * test is reported as skipped, not failed. Name such classes {@code *IT} so Failsafe runs them in
 * the integration-test phase of {@code mvn verify}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ExtendWith(DatabaseAvailable.class)
public @interface IntegrationTest {}
