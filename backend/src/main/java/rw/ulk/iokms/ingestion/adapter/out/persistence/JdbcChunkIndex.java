package rw.ulk.iokms.ingestion.adapter.out.persistence;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.ingestion.application.ChunkIndex;
import rw.ulk.iokms.ingestion.application.IndexEntry;
import rw.ulk.iokms.ingestion.application.IndexedFile;
import rw.ulk.iokms.ingestion.application.IndexedVersion;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The chunk table with its pgvector column (spec D5 §1). An item's text chunks and each of its
 * files' chunks are replaced separately, so indexing one never removes the other.
 */
@Repository
public class JdbcChunkIndex implements ChunkIndex {

  private static final String ITEM = "item";
  private static final String NUMBER = "number";
  private static final String FILE = "file";

  private static final String REMOVE = "DELETE FROM chunk WHERE item_id = :item";
  private static final String REMOVE_TEXT =
      "DELETE FROM chunk WHERE item_id = :item AND file_id IS NULL";
  private static final String REMOVE_FILE = "DELETE FROM chunk WHERE file_id = :file";

  /** Text chunks are made only for a published version, so they are searchable at once. */
  private static final String INSERT_TEXT =
      """
      INSERT INTO chunk (id, version_id, item_id, position, text, embedding, model, published,
                         visibility, classification, department_id, allowed_groups)
      VALUES (:id, :version, :item, :position, :text, CAST(:embedding AS vector), :model, true,
              :visibility, :classification, :department, :groups)
      """;

  /** A file's chunks are searchable if its version is published when they are written. */
  private static final String INSERT_FILE =
      """
      INSERT INTO chunk (id, version_id, item_id, file_id, position, text, embedding, model,
                         published, visibility, classification, department_id, allowed_groups)
      VALUES (:id, :version, :item, :file, :position, :text, CAST(:embedding AS vector), :model,
              EXISTS (SELECT 1 FROM knowledge_item i
                      WHERE i.id = :item AND i.published_number >= :number
                        AND i.status <> 'ARCHIVED'),
              :visibility, :classification, :department, :groups)
      """;

  /** Publishing a version makes the files added up to it searchable. */
  private static final String PUBLISH_FILES =
      """
      UPDATE chunk c SET published = true
      FROM item_file f
      WHERE c.file_id = f.id AND c.item_id = :item AND f.version_number <= :number
        AND NOT c.published
      """;

  private static final String UPDATE_ACCESS =
      """
      UPDATE chunk SET visibility = :visibility, classification = :classification,
                       department_id = :department, allowed_groups = :groups
      WHERE item_id = :item
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcChunkIndex(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional
  public void replace(IndexedVersion version, List<IndexEntry> entries) {
    Map<String, Object> item =
        Map.of(ITEM, version.item().value(), NUMBER, version.versionNumber());
    jdbc.update(REMOVE_TEXT, item);
    MapSqlParameterSource common = access(version.policy()).addValues(item);
    jdbc.batchUpdate(INSERT_TEXT, rows(entries, common, version.versionId(), version.model()));
    jdbc.update(PUBLISH_FILES, item);
  }

  @Override
  @Transactional
  public void replaceFile(IndexedFile file, List<IndexEntry> entries) {
    jdbc.update(REMOVE_FILE, Map.of(FILE, file.fileId()));
    MapSqlParameterSource common =
        access(file.policy())
            .addValue(ITEM, file.item().value())
            .addValue(FILE, file.fileId())
            .addValue(NUMBER, file.versionNumber());
    jdbc.batchUpdate(INSERT_FILE, rows(entries, common, file.versionId(), file.model()));
  }

  @Override
  public void remove(ItemId item) {
    jdbc.update(REMOVE, Map.of(ITEM, item.value()));
  }

  @Override
  public void updateAccess(ItemId item, AccessPolicy policy) {
    jdbc.update(UPDATE_ACCESS, access(policy).addValue(ITEM, item.value()));
  }

  @Override
  public Set<ItemId> indexedItems() {
    return jdbc
        .query(
            "SELECT DISTINCT item_id FROM chunk WHERE file_id IS NULL",
            Map.of(),
            (row, number) -> new ItemId(row.getObject("item_id", UUID.class)))
        .stream()
        .collect(Collectors.toUnmodifiableSet());
  }

  private static SqlParameterSource[] rows(
      List<IndexEntry> entries, MapSqlParameterSource common, UUID version, String model) {
    return entries.stream()
        .map(entry ->
            new MapSqlParameterSource(common.getValues())
                .addValue("id", UUID.randomUUID())
                .addValue("version", version)
                .addValue("position", entry.chunk().position())
                .addValue("text", entry.chunk().text())
                .addValue("embedding", entry.vector().literal())
                .addValue("model", model))
        .toArray(SqlParameterSource[]::new);
  }

  private static MapSqlParameterSource access(AccessPolicy policy) {
    return new MapSqlParameterSource()
        .addValue("visibility", policy.visibility().name())
        .addValue("classification", policy.classification().name())
        .addValue("department", policy.ownerDepartment().value())
        .addValue(
            "groups",
            new SqlArrayValue("text", policy.allowedGroups().stream().sorted().toArray()));
  }
}
