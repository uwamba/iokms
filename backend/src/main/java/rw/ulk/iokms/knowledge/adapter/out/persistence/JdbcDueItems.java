package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.knowledge.application.DueItems;
import rw.ulk.iokms.knowledge.domain.ItemId;

@Component
class JdbcDueItems implements DueItems {

  private static final String FALLEN_DUE =
      """
      SELECT id FROM knowledge_item
      WHERE status = 'PUBLISHED' AND review_due_at <= :now
      ORDER BY review_due_at, id
      """;

  private static final String STILL_DUE =
      "SELECT id FROM knowledge_item WHERE status = 'DUE_FOR_REVIEW' ORDER BY review_due_at, id";

  private final NamedParameterJdbcTemplate jdbc;

  JdbcDueItems(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<ItemId> fallenDue(Instant now) {
    return jdbc.query(
        FALLEN_DUE,
        new MapSqlParameterSource("now", Timestamp.from(now)),
        (row, n) -> new ItemId(row.getObject("id", UUID.class)));
  }

  @Override
  public List<ItemId> stillDue() {
    return jdbc.query(
        STILL_DUE,
        new MapSqlParameterSource(),
        (row, n) -> new ItemId(row.getObject("id", UUID.class)));
  }
}
