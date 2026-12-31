package rw.ulk.iokms;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** The Flyway migrations build the schema of spec D5 on a real PostgreSQL. */
@IntegrationTest
class FlywayMigrationIT {

  @Autowired private JdbcTemplate jdbc;

  @Test
  void createsTheTenTablesOfTheDataDesignTheTwoFileTablesAndNotifications() {
    List<String> tables =
        jdbc.queryForList(
            "SELECT table_name FROM information_schema.tables"
                + " WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'",
            String.class);

    assertThat(tables)
        .containsExactlyInAnyOrder(
            "department",
            "knowledge_type",
            "app_user",
            "knowledge_item",
            "access_policy",
            "knowledge_version",
            "review",
            "chunk",
            "audit_event",
            "outbox_event",
            "item_file",
            "ingestion_job",
            "notification");
  }

  @Test
  void createsAnIndexForEachFrequentQuery() {
    List<String> indexes =
        jdbc.queryForList(
            "SELECT indexname FROM pg_indexes WHERE schemaname = 'public'", String.class);

    assertThat(indexes)
        .contains(
            "chunk_embedding_hnsw",
            "chunk_text_fts",
            "chunk_access",
            "chunk_allowed_groups",
            "outbox_event_unsent",
            "audit_event_occurred_at",
            "knowledge_item_due_idx",
            "notification_unread_idx");
  }

  @Test
  void theVectorIndexIsHnswAndTheUnsentIndexIsPartial() {
    String hnsw =
        jdbc.queryForObject(
            "SELECT indexdef FROM pg_indexes WHERE indexname = 'chunk_embedding_hnsw'",
            String.class);
    String unsent =
        jdbc.queryForObject(
            "SELECT indexdef FROM pg_indexes WHERE indexname = 'outbox_event_unsent'",
            String.class);

    assertThat(hnsw).contains("USING hnsw").contains("vector_cosine_ops");
    assertThat(unsent).contains("(\"position\")").contains("WHERE (sent_at IS NULL)");
  }

  @Test
  void embeddingsHave768Dimensions() {
    String type =
        jdbc.queryForObject(
            "SELECT format_type(atttypid, atttypmod) FROM pg_attribute"
                + " WHERE attrelid = 'chunk'::regclass AND attname = 'embedding'",
            String.class);

    assertThat(type).isEqualTo("vector(768)");
  }
}
