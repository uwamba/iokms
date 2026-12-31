package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.audit.domain.ChainVerifier;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.Review;
import rw.ulk.iokms.knowledge.domain.ReviewDecision;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/** The whole four-eyes flow on the real database: author submits, another person reviews. */
@IntegrationTest
@Transactional
class ReviewFlowIT {

  @Autowired private ItemCommands commands;
  @Autowired private ReviewCommands reviews;
  @Autowired private ItemReader reader;
  @Autowired private ReviewLog reviewLog;
  @Autowired private KnowledgeTypeRepository types;
  @Autowired private AuditLog auditLog;
  @Autowired private JdbcTemplate jdbc;

  private KnowledgeType runbook;
  private SignedInUser alice;
  private SignedInUser bob;

  @BeforeEach
  void world() {
    UUID it = TestData.department(jdbc);
    runbook =
        types.save(KnowledgeType.create(new DepartmentId(it), "Runbook " + it, 90, List.of()));
    alice = signedIn(TestData.user(jdbc, it), "author");
    bob = signedIn(TestData.user(jdbc, it), "reviewer");
  }

  private static SignedInUser signedIn(String id, String role) {
    return new SignedInUser(new UserId(id), id, id, Set.of("reader", role), Set.of());
  }

  private ItemId submittedByAlice() {
    ItemId id =
        commands.create(
            alice,
            runbook.id(),
            new ItemInput(
                "Core database recovery",
                "Restore from backup",
                Map.of(),
                new ItemInput.PolicyInput(
                    Visibility.ORGANIZATION, Classification.INTERNAL, Set.of())));
    commands.submit(alice, id);
    return id;
  }

  private List<Map<String, Object>> reviewRows(ItemId id) {
    return jdbc.queryForList(
        """
        SELECT r.decision, r.comment, r.reviewer_id, v.number
        FROM review r JOIN knowledge_version v ON v.id = r.version_id
        WHERE v.item_id = ? ORDER BY r.decided_at
        """,
        id.value());
  }

  @Test
  void aReviewerReadsTheSubmittedItemAndApprovesIt() {
    ItemId id = submittedByAlice();
    assertThat(reader.awaitingReview(bob, new Paging(0, 100)).items())
        .anyMatch(row -> row.id().equals(id.value().toString()));
    assertThat(reader.get(bob, id).draft()).isPresent();

    reviews.approve(bob, id);

    ItemDetail detail = reader.get(bob, id);
    assertThat(detail.summary().status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(detail.published()).isPresent();
    assertThat(reviewRows(id))
        .singleElement()
        .satisfies(row -> {
          assertThat(row).containsEntry("decision", "APPROVED");
          assertThat(row).containsEntry("reviewer_id", bob.id().value());
          assertThat(row).containsEntry("number", 1);
        });
    Instant due =
        jdbc.queryForObject(
                "SELECT review_due_at FROM knowledge_item WHERE id = ?",
                OffsetDateTime.class,
                id.value())
            .toInstant();
    assertThat(Duration.between(Instant.now(), due))
        .isBetween(Duration.ofDays(89), Duration.ofDays(90));
    assertThat(new ChainVerifier().verify(auditLog.allInOrder()).isIntact()).isTrue();
  }

  @Test
  void aSendBackKeepsTheCommentAndReturnsTheDraftToItsOwner() {
    ItemId id = submittedByAlice();

    reviews.sendBack(bob, id, "Add the restore command");

    assertThat(reader.get(alice, id).summary().status()).isEqualTo(ItemStatus.DRAFT);
    assertThat(reader.reviewed(bob, id).draft()).isEmpty();
    assertThat(reviewRows(id))
        .singleElement()
        .satisfies(row -> assertThat(row).containsEntry("comment", "Add the restore command"));
  }

  @Test
  void theAuthorCannotApproveTheirOwnItem() {
    ItemId id = submittedByAlice();
    SignedInUser aliceAsReviewer = signedIn(alice.id().value(), "reviewer");

    assertThatThrownBy(() -> reviews.approve(aliceAsReviewer, id)).isInstanceOf(Forbidden.class);
  }

  @Test
  void aReviewOfAMissingVersionIsRefused() {
    ItemId id = submittedByAlice();

    assertThatThrownBy(() ->
            reviewLog.record(
                new Review(id, 7, bob.id(), ReviewDecision.APPROVED, "", Instant.now())))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("has no version 7");
  }
}
