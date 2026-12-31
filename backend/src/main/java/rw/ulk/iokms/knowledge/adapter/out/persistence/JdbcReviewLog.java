package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.knowledge.application.ReviewLog;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.Review;

/** Stores review decisions in {@code review} and the next review date on the item. */
@Component
class JdbcReviewLog implements ReviewLog {

  private static final String RECORD =
      """
      INSERT INTO review (id, version_id, reviewer_id, decision, comment, decided_at)
      SELECT :id, v.id, :reviewer, :decision, :comment, :decidedAt
      FROM knowledge_version v
      WHERE v.item_id = :item AND v.number = :number
      """;

  private static final String SCHEDULE =
      "UPDATE knowledge_item SET review_due_at = :dueAt WHERE id = :item";

  private static final int ONE_ROW = 1;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcReviewLog(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public void record(Review review) {
    int stored =
        jdbc.update(
            RECORD,
            new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("reviewer", review.reviewer().value())
                .addValue("decision", review.decision().name())
                .addValue("comment", review.comment())
                .addValue("decidedAt", timestamp(review.decidedAt()))
                .addValue("item", review.item().value())
                .addValue("number", review.versionNumber()));
    if (stored != ONE_ROW) {
      throw new IllegalStateException(
          "item " + review.item().value() + " has no version " + review.versionNumber());
    }
  }

  @Override
  @Transactional
  public void scheduleNextReview(ItemId item, Instant dueAt) {
    jdbc.update(
        SCHEDULE,
        new MapSqlParameterSource()
            .addValue("dueAt", timestamp(dueAt))
            .addValue("item", item.value()));
  }

  // The PostgreSQL driver maps java.sql.Timestamp to timestamptz without guessing a zone
  private static Timestamp timestamp(Instant instant) {
    return Timestamp.from(instant);
  }
}
