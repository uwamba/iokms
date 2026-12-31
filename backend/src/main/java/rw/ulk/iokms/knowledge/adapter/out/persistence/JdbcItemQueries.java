package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.knowledge.application.ItemPage;
import rw.ulk.iokms.knowledge.application.ItemQueries;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/**
 * Item lists in plain SQL, with access filtered inside the query (spec D2 §4 step 4).
 *
 * <p>{@link #ACCESS} is the SQL form of {@code AccessPolicyEvaluator}: match the policy (whole
 * organization, the item type's department, or an allowed group), then check the classification
 * against the viewer's clearance. {@code AccessSqlAgreesIT} checks that both give the same answers.
 */
@Component
class JdbcItemQueries implements ItemQueries {

  private static final String RANK_OF_CLASSIFICATION =
      "CASE p.classification WHEN 'INTERNAL' THEN 1 WHEN 'CONFIDENTIAL' THEN 2 ELSE 3 END";

  private static final String RANK_OF_CLEARANCE =
      "CASE CAST(:clearance AS text) WHEN 'INTERNAL' THEN 1 WHEN 'CONFIDENTIAL' THEN 2 ELSE 3 END";

  static final String ACCESS =
      "((p.visibility = 'ORGANIZATION'"
          + " OR (p.visibility IN ('DEPARTMENT', 'GROUPS')"
          + " AND t.department_id = CAST(:department AS uuid))"
          + " OR (p.visibility = 'GROUPS' AND p.allowed_groups && :groups))"
          + " AND "
          + RANK_OF_CLASSIFICATION
          + " <= "
          + RANK_OF_CLEARANCE
          + ")";

  private static final String FROM =
      """
      FROM knowledge_item i
      JOIN knowledge_type t ON t.id = i.type_id
      JOIN app_user u ON u.id = i.owner_id
      JOIN access_policy p ON p.item_id = i.id
      """;

  private static final String COLUMNS =
      """
      SELECT i.id, i.title, i.type_id, t.name AS type_name, i.status, i.owner_id,
             u.display_name AS owner_name, i.updated_at
      """;

  private static final String VISIBLE =
      " WHERE (i.owner_id = :me OR (i.published_number > 0 AND i.status <> 'ARCHIVED' AND "
          + ACCESS
          + ")) AND (CAST(:status AS text) IS NULL OR i.status = CAST(:status AS text))";

  private static final String AWAITING_REVIEW =
      " WHERE i.status = 'IN_REVIEW' AND i.owner_id <> :me AND " + ACCESS;

  private static final String PAGE = " LIMIT :size OFFSET :offset";

  private final NamedParameterJdbcTemplate jdbc;

  JdbcItemQueries(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(readOnly = true)
  public ItemPage visibleTo(Viewer viewer, Optional<ItemStatus> status, Paging paging) {
    MapSqlParameterSource params =
        viewerParams(viewer).addValue("status", status.map(Enum::name).orElse(null));
    return page(VISIBLE, " ORDER BY i.updated_at DESC, i.id", params, paging);
  }

  @Override
  @Transactional(readOnly = true)
  public ItemPage awaitingReview(Viewer viewer, Paging paging) {
    return page(AWAITING_REVIEW, " ORDER BY i.updated_at, i.id", viewerParams(viewer), paging);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<ItemSummary> summary(ItemId id) {
    return jdbc
        .query(
            COLUMNS + FROM + " WHERE i.id = :id",
            new MapSqlParameterSource("id", id.value()),
            (row, n) -> toSummary(row))
        .stream()
        .findFirst();
  }

  private ItemPage page(String where, String order, MapSqlParameterSource params, Paging paging) {
    params.addValue("size", paging.size()).addValue("offset", paging.offset());
    List<ItemSummary> items =
        jdbc.query(COLUMNS + FROM + where + order + PAGE, params, (row, n) -> toSummary(row));
    Long total = jdbc.queryForObject("SELECT count(*) " + FROM + where, params, Long.class);
    return new ItemPage(items, total == null ? 0 : total);
  }

  private static MapSqlParameterSource viewerParams(Viewer viewer) {
    return new MapSqlParameterSource()
        .addValue("me", viewer.userId().value())
        .addValue("department", viewer.department().map(d -> d.value()).orElse(null))
        .addValue("groups", new SqlArrayValue("text", viewer.groups().toArray()))
        .addValue("clearance", viewer.clearance().name());
  }

  private static ItemSummary toSummary(ResultSet row) throws SQLException {
    return new ItemSummary(
        row.getObject("id", UUID.class).toString(),
        row.getString("title"),
        row.getObject("type_id", UUID.class).toString(),
        row.getString("type_name"),
        ItemStatus.valueOf(row.getString("status")),
        row.getString("owner_id"),
        row.getString("owner_name"),
        row.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
