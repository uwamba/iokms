package rw.ulk.iokms.analytics.adapter.out.persistence;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.analytics.application.AnalyticsReads;
import rw.ulk.iokms.analytics.application.OverdueRow;
import rw.ulk.iokms.analytics.application.QuestionCounts;

@Component
class JdbcAnalytics implements AnalyticsReads {

  /** The audit subject of a question that found nothing ends with an empty item list. */
  private static final String NOTHING_FOUND = "subject LIKE '%| items: '";

  private static final String PER_DAY =
      """
      SELECT (occurred_at AT TIME ZONE :zone)::date AS day, count(*) AS questions
      FROM audit_event
      WHERE action = 'QUESTION_ASKED' AND occurred_at >= :from
      GROUP BY 1
      """;

  private static final String COUNTS =
      """
      SELECT count(*) FILTER (WHERE action = 'QUESTION_ASKED' AND NOT %1$s) AS with_sources,
             count(*) FILTER (WHERE action = 'QUESTION_ASKED' AND %1$s) AS nothing_found,
             count(*) FILTER (WHERE action = 'ANSWER_FAILED') AS failed
      FROM audit_event
      WHERE occurred_at >= :from
      """
          .formatted(NOTHING_FOUND);

  private static final String BY_STATUS =
      "SELECT status, count(*) AS items FROM knowledge_item GROUP BY status";

  private static final String LIVE_SCORES =
      """
      SELECT trust_score FROM knowledge_item
      WHERE status IN ('PUBLISHED', 'DUE_FOR_REVIEW') AND trust_score IS NOT NULL
      """;

  private static final String DUE =
      """
      SELECT i.id, i.title, COALESCE(NULLIF(u.display_name, ''), u.id) AS owner_name,
             i.review_due_at
      FROM knowledge_item i JOIN app_user u ON u.id = i.owner_id
      WHERE i.status = 'DUE_FOR_REVIEW'
      ORDER BY i.review_due_at, i.id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcAnalytics(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Map<LocalDate, Long> questionsPerDay(Instant from, ZoneId zone) {
    return jdbc
        .query(
            PER_DAY,
            new MapSqlParameterSource()
                .addValue("zone", zone.getId())
                .addValue("from", Timestamp.from(from)),
            (row, n) ->
                Map.entry(row.getObject("day", Date.class).toLocalDate(), row.getLong("questions")))
        .stream()
        .collect(toMap());
  }

  @Override
  public QuestionCounts questionCounts(Instant from) {
    return jdbc.queryForObject(
        COUNTS,
        new MapSqlParameterSource("from", Timestamp.from(from)),
        (row, n) ->
            new QuestionCounts(
                row.getLong("with_sources"), row.getLong("nothing_found"), row.getLong("failed")));
  }

  @Override
  public Map<String, Long> itemsByStatus() {
    return jdbc
        .query(
            BY_STATUS,
            new MapSqlParameterSource(),
            (row, n) -> Map.entry(row.getString("status"), row.getLong("items")))
        .stream()
        .collect(toMap());
  }

  private static <K> Collector<Map.Entry<K, Long>, ?, Map<K, Long>> toMap() {
    return Collectors.toMap(
        Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new);
  }

  @Override
  public List<Double> liveTrustScores() {
    return jdbc.queryForList(LIVE_SCORES, new MapSqlParameterSource(), Double.class);
  }

  @Override
  public List<OverdueRow> dueForReview() {
    return jdbc.query(
        DUE,
        new MapSqlParameterSource(),
        (row, n) ->
            new OverdueRow(
                row.getObject("id", UUID.class),
                row.getString("title"),
                row.getString("owner_name"),
                row.getObject("review_due_at", Timestamp.class).toInstant()));
  }
}
