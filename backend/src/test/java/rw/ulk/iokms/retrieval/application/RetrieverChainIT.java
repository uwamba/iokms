package rw.ulk.iokms.retrieval.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.FakeEmbedding;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.ingestion.application.IngestionContext;
import rw.ulk.iokms.ingestion.application.IngestionPipeline;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.shared.domain.UserId;

/** The whole retriever chain on the real database, with a fake model. */
@IntegrationTest
@Transactional
@Import({PublishedItems.class, FakeEmbedding.class})
class RetrieverChainIT {

  @Autowired private Retriever retriever;
  @Autowired private PublishedItems items;

  @Autowired
  @Qualifier("textPipeline")
  private IngestionPipeline pipeline;

  @Autowired private JdbcTemplate jdbc;

  @BeforeEach
  void department() {
    items.freshDepartment();
  }

  private ItemId indexed(String content) {
    ItemId item = items.published(content);
    pipeline.run(new IngestionContext(item, OptionalInt.empty()));
    return item;
  }

  @Test
  void theAuthorFindsTheirDepartmentsItemAndTheQuestionIsAudited() {
    ItemId item = indexed("Switch the MX record to the standby mail server.");
    long auditedBefore = jdbc.queryForObject("SELECT count(*) FROM audit_event", Long.class);

    List<Passage> found =
        retriever.retrieve(RetrievalQuery.of("standby mail server", items.author(), 6));

    assertThat(found).isNotEmpty().allSatisfy(p -> assertThat(p.item()).isEqualTo(item));
    assertThat(found.get(0).score()).isPositive();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_event", Long.class))
        .isEqualTo(auditedBefore + 1);
    assertThat(
            jdbc.queryForObject(
                "SELECT subject FROM audit_event WHERE action = 'QUESTION_ASKED'"
                    + " ORDER BY sequence DESC LIMIT 1",
                String.class))
        .isEqualTo("question: standby mail server | items: " + item.value());
  }

  @Test
  void someoneFromAnotherDepartmentFindsNothingOfIt() {
    indexed("Switch the MX record to the standby mail server.");
    String strangerId = TestData.user(jdbc, TestData.department(jdbc));
    SignedInUser stranger =
        new SignedInUser(new UserId(strangerId), "eve", "Eve", Set.of("reader"), Set.of());

    List<Passage> found = retriever.retrieve(RetrievalQuery.of("standby mail server", stranger, 6));

    assertThat(found)
        .noneMatch(p ->
            p.itemTitle().equals("Core database recovery")
                && p.text().contains("standby mail server"));
  }
}
