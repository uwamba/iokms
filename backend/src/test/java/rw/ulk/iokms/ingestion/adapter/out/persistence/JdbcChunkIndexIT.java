package rw.ulk.iokms.ingestion.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.ingestion.application.IndexEntry;
import rw.ulk.iokms.ingestion.application.IndexedVersion;
import rw.ulk.iokms.ingestion.domain.Chunk;
import rw.ulk.iokms.knowledge.application.PublishedContent;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.domain.ItemId;

@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class JdbcChunkIndexIT {

  @Autowired private JdbcChunkIndex index;
  @Autowired private PublishedItems items;
  @Autowired private PublishedSource source;
  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void department() {
    items.freshDepartment();
  }

  private static List<IndexEntry> entries(String... texts) {
    return IntStream.range(0, texts.length)
        .mapToObj(i -> new IndexEntry(new Chunk(i, texts[i]), FakeEmbedding.vector(texts[i])))
        .toList();
  }

  private IndexedVersion version(PublishedContent content) {
    return new IndexedVersion(
        content.item(), content.versionId(), content.versionNumber(), content.policy(), "m1");
  }

  private List<Map<String, Object>> rows(ItemId id) {
    return jdbc.queryForList(
        """
        SELECT position, text, model, published, visibility, classification, department_id,
               allowed_groups::text AS groups, vector_dims(embedding) AS dims, version_id
        FROM chunk WHERE item_id = ? ORDER BY position
        """,
        id.value());
  }

  @Test
  void chunksAreStoredWithVectorModelAndTheAccessCopy() {
    ItemId id = items.published("Text");
    PublishedContent content = source.published(id).orElseThrow();

    index.replace(version(content), entries("first", "second"));

    assertThat(rows(id))
        .hasSize(2)
        .allSatisfy(row -> {
          assertThat(row).containsEntry("model", "m1").containsEntry("published", true);
          assertThat(row).containsEntry("dims", 768).containsEntry("groups", "{}");
          assertThat(row).containsEntry("visibility", "DEPARTMENT");
          assertThat(row).containsEntry("classification", "INTERNAL");
          assertThat(row)
              .containsEntry("department_id", content.policy().ownerDepartment().value());
          assertThat(row).containsEntry("version_id", content.versionId());
        });
    assertThat(rows(id)).extracting(row -> row.get("text")).containsExactly("first", "second");
    assertThat(index.indexedItems()).contains(id);
  }

  @Test
  void replacingTwiceLeavesOneSetOfChunks() {
    ItemId id = items.published("Text");
    IndexedVersion version = version(source.published(id).orElseThrow());

    index.replace(version, entries("a", "b", "c"));
    index.replace(version, entries("a", "b", "c"));

    assertThat(rows(id)).hasSize(3);
    index.replace(version, entries("only"));
    assertThat(rows(id)).extracting(row -> row.get("text")).containsExactly("only");
  }

  @Test
  void aNewVersionsChunksReplaceTheOldVersions() {
    ItemId id = items.published("First");
    index.replace(version(source.published(id).orElseThrow()), entries("old"));
    items.republish(id, "Second");
    PublishedContent second = source.published(id).orElseThrow();

    index.replace(version(second), entries("new"));

    assertThat(rows(id))
        .singleElement()
        .satisfies(row ->
            assertThat(row)
                .containsEntry("text", "new")
                .containsEntry("version_id", second.versionId()));
  }

  @Test
  void newAccessRulesReachEveryChunkOfTheItem() {
    ItemId id = items.published("Text");
    PublishedContent content = source.published(id).orElseThrow();
    index.replace(version(content), entries("a", "b"));
    AccessPolicy narrower =
        AccessPolicy.forGroups(
            Classification.CONFIDENTIAL, content.policy().ownerDepartment(), Set.of("ops", "dba"));

    index.updateAccess(id, narrower);

    assertThat(rows(id))
        .allSatisfy(row -> {
          assertThat(row).containsEntry("visibility", Visibility.GROUPS.name());
          assertThat(row).containsEntry("classification", "CONFIDENTIAL");
          assertThat(row).containsEntry("groups", "{dba,ops}");
        });
  }

  @Test
  void removingLeavesNothingOfTheItem() {
    ItemId id = items.published("Text");
    index.replace(version(source.published(id).orElseThrow()), entries("a"));

    index.remove(id);

    assertThat(rows(id)).isEmpty();
    assertThat(index.indexedItems()).doesNotContain(id);
  }
}
