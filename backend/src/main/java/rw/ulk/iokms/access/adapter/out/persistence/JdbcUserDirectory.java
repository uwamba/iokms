package rw.ulk.iokms.access.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import rw.ulk.iokms.access.application.UserDirectory;
import rw.ulk.iokms.access.application.UserProfile;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/**
 * Reads and records users in {@code app_user}. Plain SQL: one join for the department name and an
 * insert that ignores a user recorded at the same moment by a parallel request.
 */
@Component
class JdbcUserDirectory implements UserDirectory {

  private static final String FIND =
      """
      SELECT u.department_id, d.name AS department_name, u.clearance
      FROM app_user u LEFT JOIN department d ON d.id = u.department_id
      WHERE u.id = ?
      """;

  private static final String RECORD =
      "INSERT INTO app_user (id, display_name) VALUES (?, ?) ON CONFLICT (id) DO NOTHING";

  private final JdbcTemplate jdbc;
  private final TransactionTemplate ownTransaction;

  JdbcUserDirectory(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
    this.jdbc = jdbc;
    this.ownTransaction = new TransactionTemplate(transactions);
    this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  /**
   * The user's profile, recording them on their first request. The record is written in its own
   * short transaction, so a first request that only reads (inside a read-only transaction) works
   * too.
   */
  @Override
  public UserProfile profileOf(UserId id, String displayName) {
    Optional<UserProfile> known = find(id);
    if (known.isPresent()) {
      return known.get();
    }
    ownTransaction.executeWithoutResult(
        status -> jdbc.update(RECORD, id.value(), displayName == null ? "" : displayName));
    return find(id).orElseThrow();
  }

  private Optional<UserProfile> find(UserId id) {
    return jdbc.query(FIND, (row, rowNumber) -> toProfile(row), id.value()).stream().findFirst();
  }

  private static UserProfile toProfile(ResultSet row) throws SQLException {
    Optional<DepartmentId> department =
        Optional.ofNullable(row.getObject("department_id", UUID.class)).map(DepartmentId::new);
    return new UserProfile(
        department,
        row.getString("department_name"),
        Classification.valueOf(row.getString("clearance")));
  }
}
