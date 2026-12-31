package rw.ulk.iokms.ingestion.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import rw.ulk.iokms.ingestion.application.IngestionJobView;
import rw.ulk.iokms.ingestion.application.IngestionJobs;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.jobs.application.JobWorker;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The {@code ingestion_job} table: the status users see for each upload. */
@Repository
class JdbcIngestionJobs implements IngestionJobs {

  private static final String ID = "id";

  private static final String INSERT =
      """
      INSERT INTO ingestion_job (id, item_id, file_id, status)
      VALUES (:id, :item, :file, 'QUEUED')
      """;

  private static final String SELECT =
      """
      SELECT j.*, f.file_name, f.size_bytes
      FROM ingestion_job j JOIN item_file f ON f.id = j.file_id
      """;

  private static final String RUNNING =
      """
      UPDATE ingestion_job SET status = 'RUNNING', step = NULL, attempts = :attempt, error = NULL,
                               updated_at = now()
      WHERE id = :id
      """;

  private static final String REACHED =
      "UPDATE ingestion_job SET step = :step, updated_at = now() WHERE id = :id";

  private static final String SUCCEEDED =
      """
      UPDATE ingestion_job SET status = 'SUCCEEDED', chunk_count = :count, error = NULL,
                               updated_at = now()
      WHERE id = :id
      """;

  private static final String FAILED =
      """
      UPDATE ingestion_job SET status = :status, error = :error, updated_at = now()
      WHERE id = :id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcIngestionJobs(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void create(UUID jobId, ItemId item, UUID fileId) {
    jdbc.update(INSERT, Map.of(ID, jobId, "item", item.value(), "file", fileId));
  }

  @Override
  public Optional<IngestionJobView> find(UUID jobId) {
    return jdbc
        .query(SELECT + "WHERE j.id = :id", Map.of(ID, jobId), (row, n) -> toView(row))
        .stream()
        .findFirst();
  }

  @Override
  public List<IngestionJobView> forItem(ItemId item) {
    return jdbc.query(
        SELECT + "WHERE j.item_id = :item ORDER BY j.created_at DESC, j.id",
        Map.of("item", item.value()),
        (row, n) -> toView(row));
  }

  @Override
  public void running(UUID jobId, int attempt) {
    jdbc.update(RUNNING, Map.of(ID, jobId, "attempt", attempt));
  }

  @Override
  public void reached(UUID jobId, StepName step) {
    jdbc.update(REACHED, Map.of(ID, jobId, "step", step.name()));
  }

  @Override
  public void succeeded(UUID jobId, int chunkCount) {
    jdbc.update(SUCCEEDED, Map.of(ID, jobId, "count", chunkCount));
  }

  @Override
  public void failed(UUID jobId, String error, boolean willRetry) {
    IngestionStatus status = willRetry ? IngestionStatus.FAILED : IngestionStatus.DEAD_LETTER;
    jdbc.update(
        FAILED,
        new MapSqlParameterSource()
            .addValue(ID, jobId)
            .addValue("status", status.name())
            .addValue("error", error));
  }

  private static IngestionJobView toView(ResultSet row) throws SQLException {
    String step = row.getString("step");
    return new IngestionJobView(
        row.getObject(ID, UUID.class),
        row.getObject("item_id", UUID.class),
        row.getString("file_name"),
        row.getLong("size_bytes"),
        IngestionStatus.valueOf(row.getString("status")),
        step == null ? null : StepName.valueOf(step),
        row.getInt("attempts"),
        JobWorker.MAX_ATTEMPTS,
        row.getString("error"),
        row.getObject("chunk_count", Integer.class),
        row.getObject("created_at", OffsetDateTime.class).toInstant(),
        row.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
