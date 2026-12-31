package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemPolicies;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/** Stores each item's access policy in {@code access_policy}; one row per item. */
@Component
class JdbcItemPolicies implements ItemPolicies {

  private static final String SAVE =
      """
      INSERT INTO access_policy (id, item_id, visibility, classification, allowed_groups)
      VALUES (:id, :item, :visibility, :classification, :groups)
      ON CONFLICT (item_id) DO UPDATE SET
          visibility = EXCLUDED.visibility,
          classification = EXCLUDED.classification,
          allowed_groups = EXCLUDED.allowed_groups
      """;

  private static final String FIND =
      """
      SELECT p.visibility, p.classification, p.allowed_groups, t.department_id
      FROM access_policy p
      JOIN knowledge_item i ON i.id = p.item_id
      JOIN knowledge_type t ON t.id = i.type_id
      WHERE p.item_id = :item
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcItemPolicies(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public void save(ItemId item, AccessPolicy policy) {
    jdbc.update(
        SAVE,
        new MapSqlParameterSource()
            .addValue("id", UUID.randomUUID())
            .addValue("item", item.value())
            .addValue("visibility", policy.visibility().name())
            .addValue("classification", policy.classification().name())
            .addValue("groups", new SqlArrayValue("text", policy.allowedGroups().toArray())));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<AccessPolicy> find(ItemId item) {
    return jdbc
        .query(FIND, new MapSqlParameterSource("item", item.value()), (row, n) -> toPolicy(row))
        .stream()
        .findFirst();
  }

  static AccessPolicy toPolicy(ResultSet row) throws SQLException {
    String[] groups = (String[]) row.getArray("allowed_groups").getArray();
    return new AccessPolicy(
        Visibility.valueOf(row.getString("visibility")),
        Classification.valueOf(row.getString("classification")),
        new DepartmentId(row.getObject("department_id", UUID.class)),
        Set.of(groups));
  }
}
