package rw.ulk.iokms.retrieval.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.retrieval.application.PassageIndex;
import rw.ulk.iokms.retrieval.domain.Passage;

/**
 * The vector and keyword searches of spec D5 §3. Both share one access filter on the copy of the
 * rules each chunk carries: published, not archived, visible to the viewer's department or groups,
 * and classified at or below the viewer's clearance.
 */
@Repository
class JdbcPassageIndex implements PassageIndex {

  private static final String RANK_OF_CLASSIFICATION =
      "CASE c.classification WHEN 'INTERNAL' THEN 1 WHEN 'CONFIDENTIAL' THEN 2 ELSE 3 END";
  private static final String RANK_OF_CLEARANCE =
      "CASE CAST(:clearance AS text) WHEN 'INTERNAL' THEN 1 WHEN 'CONFIDENTIAL' THEN 2 ELSE 3 END";

  static final String ACCESS =
      "c.published AND i.status <> 'ARCHIVED'"
          + " AND (c.visibility = 'ORGANIZATION'"
          + " OR (c.visibility IN ('DEPARTMENT', 'GROUPS')"
          + " AND c.department_id = CAST(:department AS uuid))"
          + " OR (c.visibility = 'GROUPS' AND c.allowed_groups && :groups))"
          + " AND "
          + RANK_OF_CLASSIFICATION
          + " <= "
          + RANK_OF_CLEARANCE;

  private static final String COLUMNS =
      """
      c.id, c.item_id, i.title, v.number, c.text, i.trust_score
      FROM chunk c
      JOIN knowledge_item i ON i.id = c.item_id
      JOIN knowledge_version v ON v.id = c.version_id
      """;

  /**
   * The HNSW index is approximate and filters after it walks the graph; iterative scans keep
   * walking until enough allowed chunks are found (pgvector 0.8). Their order can be slightly off,
   * so the hits are sorted again.
   */
  private static final String NEAREST_QUERY =
      "WITH hits AS MATERIALIZED (SELECT c.embedding <=> CAST(:vector AS vector) AS distance, "
          + COLUMNS
          + " WHERE "
          + ACCESS
          + " AND c.embedding IS NOT NULL ORDER BY distance LIMIT :limit)"
          + " SELECT * FROM hits ORDER BY distance, id";

  /** Words are OR-ed, so a chunk matching some of the question's words is still found. */
  private static final String WORDS =
      "to_tsquery('simple', replace(plainto_tsquery('simple', :question)::text, '&', '|'))";

  private static final String MATCHING_QUERY =
      "SELECT ts_rank(to_tsvector('simple', c.text), "
          + WORDS
          + ") AS rank, "
          + COLUMNS
          + " WHERE "
          + ACCESS
          + " AND to_tsvector('simple', c.text) @@ "
          + WORDS
          + " ORDER BY rank DESC, c.id LIMIT :limit";

  private final NamedParameterJdbcTemplate jdbc;

  JdbcPassageIndex(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(readOnly = true)
  public List<Passage> nearest(Vector question, Viewer viewer, int limit) {
    jdbc.getJdbcTemplate().execute("SET LOCAL hnsw.iterative_scan = relaxed_order");
    return jdbc.query(
        NEAREST_QUERY,
        filter(viewer).addValue("vector", question.literal()).addValue("limit", limit),
        (row, n) -> toPassage(row));
  }

  @Override
  public List<Passage> matching(String question, Viewer viewer, int limit) {
    if (question.isBlank()) {
      return List.of();
    }
    return jdbc.query(
        MATCHING_QUERY,
        filter(viewer).addValue("question", question).addValue("limit", limit),
        (row, n) -> toPassage(row));
  }

  private static MapSqlParameterSource filter(Viewer viewer) {
    return new MapSqlParameterSource()
        .addValue("department", viewer.department().map(d -> d.value()).orElse(null))
        .addValue("groups", new SqlArrayValue("text", viewer.groups().stream().sorted().toArray()))
        .addValue("clearance", viewer.clearance().name());
  }

  private static Passage toPassage(ResultSet row) throws SQLException {
    Double trust = row.getObject("trust_score", Double.class);
    return new Passage(
        row.getObject("id", UUID.class),
        new ItemId(row.getObject("item_id", UUID.class)),
        row.getString("title"),
        row.getInt("number"),
        row.getString("text"),
        trust == null ? OptionalDouble.empty() : OptionalDouble.of(trust),
        0,
        0);
  }
}
