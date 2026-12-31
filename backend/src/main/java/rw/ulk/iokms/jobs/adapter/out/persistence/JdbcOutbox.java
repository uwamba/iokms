package rw.ulk.iokms.jobs.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.application.UnsentJobs;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;

/** The outbox_event table (spec D5 §2). Both methods join the caller's transaction or refuse. */
@Repository
public class JdbcOutbox implements Outbox, UnsentJobs {

  private static final TypeReference<Map<String, String>> PAYLOAD = new TypeReference<>() {};

  private static final String ADD =
      """
      INSERT INTO outbox_event (id, event_type, aggregate_id, payload)
      VALUES (:id, :type, :subject, CAST(:payload AS jsonb))
      """;

  private static final String CLAIM =
      """
      SELECT id, event_type, aggregate_id, payload::text AS payload
      FROM outbox_event
      WHERE sent_at IS NULL
      ORDER BY position
      LIMIT :limit
      FOR UPDATE SKIP LOCKED
      """;

  private static final String MARK_SENT =
      "UPDATE outbox_event SET sent_at = now() WHERE id IN (:ids)";

  private final NamedParameterJdbcTemplate jdbc;
  private final ObjectMapper json;

  JdbcOutbox(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void add(Job job) {
    jdbc.update(
        ADD,
        new MapSqlParameterSource()
            .addValue("id", job.id())
            .addValue("type", job.type().name())
            .addValue("subject", job.subjectId())
            .addValue("payload", write(job.payload())));
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public List<Job> claim(int limit) {
    return jdbc.query(CLAIM, Map.of("limit", limit), (row, number) -> job(row));
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void markSent(List<UUID> jobIds) {
    if (!jobIds.isEmpty()) {
      jdbc.update(MARK_SENT, Map.of("ids", jobIds));
    }
  }

  private Job job(ResultSet row) throws SQLException {
    return new Job(
        row.getObject("id", UUID.class),
        JobType.valueOf(row.getString("event_type")),
        row.getObject("aggregate_id", UUID.class),
        read(row.getString("payload")),
        Job.FIRST_ATTEMPT);
  }

  private String write(Map<String, String> payload) {
    try {
      return json.writeValueAsString(payload);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("cannot write a job payload", e);
    }
  }

  private Map<String, String> read(String payload) {
    try {
      return json.readValue(payload, PAYLOAD);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("cannot read a job payload", e);
    }
  }
}
