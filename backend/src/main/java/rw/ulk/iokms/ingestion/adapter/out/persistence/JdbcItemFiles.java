package rw.ulk.iokms.ingestion.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import rw.ulk.iokms.ingestion.application.ItemFiles;
import rw.ulk.iokms.ingestion.application.StoredFile;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.UserId;

/** The {@code item_file} table: one row per file added to an item. */
@Repository
class JdbcItemFiles implements ItemFiles {

  private static final String INSERT =
      """
      INSERT INTO item_file (id, item_id, version_id, version_number, file_key, file_name,
                             media_type, size_bytes, sha256, uploaded_by)
      VALUES (:id, :item, :version, :number, :key, :name, :type, :size, :sha256, :uploadedBy)
      """;

  private static final String FIND = "SELECT * FROM item_file WHERE id = :id";

  private final NamedParameterJdbcTemplate jdbc;

  JdbcItemFiles(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void save(StoredFile file) {
    jdbc.update(
        INSERT,
        new MapSqlParameterSource()
            .addValue("id", file.id())
            .addValue("item", file.item().value())
            .addValue("version", file.versionId())
            .addValue("number", file.versionNumber())
            .addValue("key", file.key())
            .addValue("name", file.fileName())
            .addValue("type", file.mediaType())
            .addValue("size", file.sizeBytes())
            .addValue("sha256", file.sha256())
            .addValue("uploadedBy", file.uploadedBy().value()));
  }

  @Override
  public Optional<StoredFile> find(UUID id) {
    return jdbc.query(FIND, Map.of("id", id), (row, n) -> toFile(row)).stream().findFirst();
  }

  private static StoredFile toFile(ResultSet row) throws SQLException {
    return new StoredFile(
        row.getObject("id", UUID.class),
        new ItemId(row.getObject("item_id", UUID.class)),
        row.getObject("version_id", UUID.class),
        row.getInt("version_number"),
        row.getString("file_key"),
        row.getString("file_name"),
        row.getString("media_type"),
        row.getLong("size_bytes"),
        row.getString("sha256"),
        new UserId(row.getString("uploaded_by")));
  }
}
