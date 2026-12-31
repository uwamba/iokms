package rw.ulk.iokms.trust.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.trust.application.TrustFacts;
import rw.ulk.iokms.trust.application.TrustInputsSource;
import rw.ulk.iokms.trust.application.TrustScores;

/** Reads the trust facts of an item and stores its score, on {@code knowledge_item}. */
@Repository
class JdbcTrustStore implements TrustInputsSource, TrustScores {

  private static final String FACTS =
      """
      SELECT i.status, t.review_cycle_days,
             (SELECT max(r.decided_at) FROM review r
              JOIN knowledge_version v ON v.id = r.version_id
              WHERE v.item_id = i.id AND v.number = i.published_number
                AND r.decision IN ('APPROVED', 'CONFIRMED')) AS confirmed_at,
             EXISTS (SELECT 1 FROM review r
                     WHERE r.reviewer_id = i.owner_id AND r.decision = 'APPROVED')
               AS owner_approver,
             COALESCE(u.department_id = t.department_id, false) AS owner_in_department,
             (SELECT count(*) FROM jsonb_array_elements(t.field_schema) f
              WHERE (f ->> 'required')::boolean) AS required_total,
             (SELECT count(*) FROM jsonb_array_elements(t.field_schema) f
              WHERE (f ->> 'required')::boolean
                AND btrim(COALESCE(pv.fields ->> (f ->> 'key'), '')) <> '') AS required_filled
      FROM knowledge_item i
      JOIN knowledge_type t ON t.id = i.type_id
      JOIN app_user u ON u.id = i.owner_id
      LEFT JOIN knowledge_version pv ON pv.item_id = i.id AND pv.number = i.published_number
      WHERE i.id = :item
      """;

  private static final String SAVE =
      "UPDATE knowledge_item SET trust_score = :score WHERE id = :item";

  private static final String UNSCORED =
      """
      SELECT id FROM knowledge_item
      WHERE trust_score IS NULL AND published_number > 0 AND status <> 'ARCHIVED'
      ORDER BY id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcTrustStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<TrustFacts> facts(ItemId item) {
    return jdbc.query(FACTS, Map.of("item", item.value()), (row, n) -> toFacts(row)).stream()
        .findFirst();
  }

  @Override
  public void save(ItemId item, double score) {
    jdbc.update(SAVE, Map.of("item", item.value(), "score", score));
  }

  @Override
  public List<ItemId> unscoredPublished() {
    return jdbc.query(UNSCORED, Map.of(), (row, n) -> new ItemId(row.getObject("id", UUID.class)));
  }

  private static TrustFacts toFacts(ResultSet row) throws SQLException {
    return new TrustFacts(
        ItemStatus.valueOf(row.getString("status")),
        row.getInt("review_cycle_days"),
        Optional.ofNullable(row.getObject("confirmed_at", OffsetDateTime.class))
            .map(OffsetDateTime::toInstant),
        row.getBoolean("owner_approver"),
        row.getBoolean("owner_in_department"),
        row.getInt("required_filled"),
        row.getInt("required_total"));
  }
}
