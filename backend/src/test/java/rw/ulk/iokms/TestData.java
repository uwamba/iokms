package rw.ulk.iokms;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Inserts the rows that foreign keys need, for tables whose adapters come in later steps.
 *
 * <p>Every call uses fresh ids, so tests never collide.
 */
public final class TestData {

  private TestData() {}

  public static UUID department(JdbcTemplate jdbc) {
    UUID id = UUID.randomUUID();
    jdbc.update("INSERT INTO department (id, name) VALUES (?, ?)", id, "Dept " + id);
    return id;
  }

  public static String user(JdbcTemplate jdbc, UUID departmentId) {
    String id = "user-" + UUID.randomUUID();
    jdbc.update("INSERT INTO app_user (id, department_id) VALUES (?, ?)", id, departmentId);
    return id;
  }
}
