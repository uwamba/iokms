package rw.ulk.iokms.knowledge.adapter.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import rw.ulk.iokms.knowledge.application.ItemFacts;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.application.VersionKeys;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Published versions, item facts and version keys, each read in one query. */
@Repository
class JdbcPublishedSource implements PublishedSource, VersionKeys {

  private static final TypeReference<Map<String, String>> FIELDS = new TypeReference<>() {};

  /**
   * Has a published version that is not retired. A published item being edited is a draft again,
   * but its published version stays live until the new one is approved (spec D2 §2), the same rule
   * as the item list.
   */
  private static final String LIVE = "i.published_number > 0 AND i.status <> 'ARCHIVED'";

  private static final String PUBLISHED =
      """
      SELECT i.id, i.title, v.id AS version_id, v.number, v.content, v.fields::text AS fields,
             p.visibility, p.classification, p.allowed_groups, t.department_id
      FROM knowledge_item i
      JOIN knowledge_version v ON v.item_id = i.id AND v.number = i.published_number
      JOIN access_policy p ON p.item_id = i.id
      JOIN knowledge_type t ON t.id = i.type_id
      WHERE i.id = :item AND
      """
          + LIVE;

  private static final String FACTS =
      """
      SELECT i.title, p.visibility, p.classification, p.allowed_groups, t.department_id
      FROM knowledge_item i
      JOIN access_policy p ON p.item_id = i.id
      JOIN knowledge_type t ON t.id = i.type_id
      WHERE i.id = :item
      """;

  private static final String VERSION_ID =
      "SELECT id FROM knowledge_version WHERE item_id = :item AND number = :number";

  private static final String PUBLISHED_ITEMS =
      "SELECT i.id FROM knowledge_item i WHERE " + LIVE + " ORDER BY i.id";

  private final NamedParameterJdbcTemplate jdbc;
  private final ObjectMapper json;

  JdbcPublishedSource(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  @Override
  public Optional<PublishedContent> published(ItemId item) {
    return jdbc
        .query(PUBLISHED, Map.of("item", item.value()), (row, number) -> content(row))
        .stream()
        .findFirst();
  }

  @Override
  public List<ItemId> publishedItems() {
    return jdbc.query(
        PUBLISHED_ITEMS, Map.of(), (row, number) -> new ItemId(row.getObject("id", UUID.class)));
  }

  @Override
  public Optional<ItemFacts> facts(ItemId item) {
    return jdbc
        .query(
            FACTS,
            Map.of("item", item.value()),
            (row, number) -> new ItemFacts(row.getString("title"), JdbcItemPolicies.toPolicy(row)))
        .stream()
        .findFirst();
  }

  @Override
  public UUID versionId(ItemId item, int number) {
    return jdbc
        .query(
            VERSION_ID,
            Map.of("item", item.value(), "number", number),
            (row, n) -> row.getObject("id", UUID.class))
        .stream()
        .findFirst()
        .orElseThrow(
            () -> new IllegalStateException("item " + item.value() + " has no version " + number));
  }

  private PublishedContent content(ResultSet row) throws SQLException {
    return new PublishedContent(
        new ItemId(row.getObject("id", UUID.class)),
        row.getObject("version_id", UUID.class),
        row.getInt("number"),
        row.getString("title"),
        row.getString("content"),
        fields(row.getString("fields")),
        JdbcItemPolicies.toPolicy(row));
  }

  private Map<String, String> fields(String text) {
    try {
      return json.readValue(text, FIELDS);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("cannot read stored field values", e);
    }
  }
}
