package rw.ulk.iokms.audit.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.audit.application.AuditEventView;
import rw.ulk.iokms.audit.application.AuditPage;
import rw.ulk.iokms.audit.application.AuditReads;

@Component
class JdbcAuditReads implements AuditReads {

  private static final String MATCH = "CAST(:action AS text) IS NULL OR a.action = :action";

  private static final String PAGE =
      """
      SELECT a.sequence, a.occurred_at, a.actor_id, NULLIF(u.display_name, '') AS actor_name,
             a.action, a.subject, a.request_id
      FROM audit_event a LEFT JOIN app_user u ON u.id = a.actor_id
      WHERE %s
      ORDER BY a.sequence DESC
      LIMIT :size OFFSET :offset
      """
          .formatted(MATCH);

  private static final String COUNT = "SELECT count(*) FROM audit_event a WHERE " + MATCH;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcAuditReads(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public AuditPage newestFirst(Optional<String> action, int page, int size) {
    MapSqlParameterSource params =
        new MapSqlParameterSource()
            .addValue("action", action.orElse(null))
            .addValue("size", size)
            .addValue("offset", (long) page * size);
    Long total = jdbc.queryForObject(COUNT, params, Long.class);
    return new AuditPage(
        jdbc.query(PAGE, params, (row, n) -> view(row)), total == null ? 0 : total);
  }

  private static AuditEventView view(ResultSet row) throws SQLException {
    return new AuditEventView(
        row.getLong("sequence"),
        row.getObject("occurred_at", Timestamp.class).toInstant(),
        row.getString("actor_id"),
        row.getString("actor_name"),
        row.getString("action"),
        row.getString("subject"),
        row.getString("request_id"));
  }
}
