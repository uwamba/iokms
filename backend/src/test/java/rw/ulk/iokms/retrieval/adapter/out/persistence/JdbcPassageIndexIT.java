package rw.ulk.iokms.retrieval.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.AccessPolicyEvaluator;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.PublishedSource;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/**
 * The two searches on the real chunk table. The access filter must agree with {@link
 * AccessPolicyEvaluator} on the same 24 cases as Step 4, and nothing unpublished or archived may
 * come back.
 */
@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class JdbcPassageIndexIT {

  private static final Set<String> ALLOWED_GROUPS = Set.of("auditors", "hr-partners");
  private static final int ALL = 1000;

  @Autowired private JdbcPassageIndex index;
  @Autowired private PublishedItems items;
  @Autowired private PublishedSource source;
  @Autowired private JdbcTemplate jdbc;

  private final AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();
  private final DepartmentId hr = DepartmentId.newId();
  private final DepartmentId it = DepartmentId.newId();
  private ItemId item;

  @BeforeEach
  void world() {
    items.freshDepartment();
    item = items.published("Text.");
  }

  /** Stores a chunk of the test item with these access rules; returns its id. */
  private UUID chunk(String text, AccessPolicy policy, boolean published) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        """
        INSERT INTO chunk (id, version_id, item_id, position, text, embedding, model, published,
                           visibility, classification, department_id, allowed_groups)
        VALUES (?, ?, ?, (SELECT count(*) FROM chunk WHERE item_id = ?), ?, CAST(? AS vector),
                'fake', ?, ?, ?, ?, CAST(? AS text[]))
        """,
        id,
        source.published(item).orElseThrow().versionId(),
        item.value(),
        item.value(),
        text,
        FakeEmbedding.vector(text).literal(),
        published,
        policy.visibility().name(),
        policy.classification().name(),
        policy.ownerDepartment().value(),
        "{" + String.join(",", policy.allowedGroups()) + "}");
    return id;
  }

  private static AccessPolicy everyone() {
    return AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, DepartmentId.newId());
  }

  private static Viewer anyone() {
    return new Viewer(new UserId("someone"), Optional.empty(), Set.of(), Classification.INTERNAL);
  }

  private static List<UUID> ids(List<Passage> passages) {
    return passages.stream().map(Passage::chunkId).toList();
  }

  private Viewer viewer(String who, Classification clearance) {
    DepartmentId dept = who.startsWith("HR") ? hr : it;
    Set<String> groups = who.endsWith("+auditors") ? Set.of("auditors", "staff") : Set.of("staff");
    return new Viewer(new UserId("someone"), Optional.of(dept), groups, clearance);
  }

  @ParameterizedTest(name = "{0} {1} HR chunk, viewer {2} with clearance {3}")
  @CsvSource({
    "ORGANIZATION, INTERNAL,     IT,          INTERNAL",
    "ORGANIZATION, CONFIDENTIAL, IT,          INTERNAL",
    "ORGANIZATION, CONFIDENTIAL, HR,          CONFIDENTIAL",
    "ORGANIZATION, RESTRICTED,   HR,          CONFIDENTIAL",
    "ORGANIZATION, RESTRICTED,   IT,          RESTRICTED",
    "ORGANIZATION, INTERNAL,     HR+auditors, RESTRICTED",
    "DEPARTMENT,   INTERNAL,     HR,          INTERNAL",
    "DEPARTMENT,   INTERNAL,     IT,          RESTRICTED",
    "DEPARTMENT,   INTERNAL,     IT+auditors, RESTRICTED",
    "DEPARTMENT,   CONFIDENTIAL, HR,          INTERNAL",
    "DEPARTMENT,   CONFIDENTIAL, HR,          RESTRICTED",
    "DEPARTMENT,   RESTRICTED,   IT,          INTERNAL",
    "DEPARTMENT,   RESTRICTED,   HR+auditors, RESTRICTED",
    "GROUPS,       INTERNAL,     IT+auditors, INTERNAL",
    "GROUPS,       INTERNAL,     IT,          RESTRICTED",
    "GROUPS,       INTERNAL,     HR,          INTERNAL",
    "GROUPS,       INTERNAL,     HR+auditors, INTERNAL",
    "GROUPS,       CONFIDENTIAL, IT+auditors, INTERNAL",
    "GROUPS,       CONFIDENTIAL, IT+auditors, CONFIDENTIAL",
    "GROUPS,       CONFIDENTIAL, IT,          CONFIDENTIAL",
    "GROUPS,       RESTRICTED,   HR,          CONFIDENTIAL",
    "GROUPS,       RESTRICTED,   HR+auditors, RESTRICTED",
    "GROUPS,       RESTRICTED,   IT,          INTERNAL",
    "GROUPS,       RESTRICTED,   IT+auditors, RESTRICTED"
  })
  void bothSearchesAgreeWithTheEvaluator(
      Visibility visibility, Classification classification, String who, Classification clearance) {
    AccessPolicy policy =
        visibility == Visibility.GROUPS
            ? AccessPolicy.forGroups(classification, hr, ALLOWED_GROUPS)
            : AccessPolicy.of(visibility, classification, hr);
    Viewer viewer = viewer(who, clearance);
    String token = "token" + UUID.randomUUID().toString().replace("-", "");
    UUID chunk = chunk("Restore " + token, policy, true);
    boolean expected = evaluator.canSee(viewer, policy);

    boolean byWords = ids(index.matching(token, viewer, ALL)).contains(chunk);
    boolean byVector =
        ids(index.nearest(FakeEmbedding.vector("Restore " + token), viewer, ALL)).contains(chunk);

    assertThat(byWords).isEqualTo(expected);
    assertThat(byVector).isEqualTo(expected);
  }

  @Test
  void unpublishedChunksAndArchivedItemsAreNeverFound() {
    String token = "hidden" + UUID.randomUUID().toString().replace("-", "");
    UUID draftChunk = chunk(token + " draft", everyone(), false);
    UUID liveChunk = chunk(token + " live", everyone(), true);

    assertThat(ids(index.matching(token, anyone(), ALL)))
        .contains(liveChunk)
        .doesNotContain(draftChunk);

    jdbc.update("UPDATE knowledge_item SET status = 'ARCHIVED' WHERE id = ?", item.value());
    assertThat(ids(index.matching(token, anyone(), ALL))).doesNotContain(liveChunk);
    assertThat(ids(index.nearest(FakeEmbedding.vector(token + " live"), anyone(), ALL)))
        .doesNotContain(liveChunk);
  }

  @Test
  void theNearestChunkComesFirstWithWhereItComesFrom() {
    String token = UUID.randomUUID().toString();
    UUID exact = chunk("Switch the MX record " + token, everyone(), true);
    chunk("Something else entirely " + token, everyone(), true);
    jdbc.update("UPDATE knowledge_item SET trust_score = 0.7 WHERE id = ?", item.value());

    List<Passage> found =
        index.nearest(FakeEmbedding.vector("Switch the MX record " + token), anyone(), 1);

    assertThat(found)
        .singleElement()
        .satisfies(p -> {
          assertThat(p.chunkId()).isEqualTo(exact);
          assertThat(p.item()).isEqualTo(item);
          assertThat(p.itemTitle()).isEqualTo("Core database recovery");
          assertThat(p.versionNumber()).isEqualTo(1);
          assertThat(p.trust()).hasValue(0.7);
        });
  }

  @Test
  void aChunkMatchingSomeOfTheWordsIsFoundAndMoreMatchesRankHigher() {
    String token = "w" + UUID.randomUUID().toString().replace("-", "");
    UUID both = chunk("mailserver " + token + " failover", everyone(), true);
    UUID one = chunk("mailserver " + token, everyone(), true);

    List<Passage> found = index.matching(token + " failover unrelatedword", anyone(), ALL);

    assertThat(ids(found)).containsSubsequence(both, one);
    assertThat(found).allSatisfy(p -> assertThat(p.trust()).isEmpty());
  }

  @Test
  void aQuestionWithoutWordsFindsNothingByKeyword() {
    assertThat(index.matching("   ", anyone(), ALL)).isEmpty();
    assertThat(index.matching("?!", anyone(), ALL)).isEmpty();
  }
}
