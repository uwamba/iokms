package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.audit.domain.ChainVerifier;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.knowledge.domain.StaleItemException;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/** The item use cases on the real database: every adapter of Step 8b together. */
@IntegrationTest
@Transactional
class ItemFlowIT {

  @Autowired private ItemCommands commands;
  @Autowired private ItemReader reader;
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
        types.save(
            KnowledgeType.create(
                new DepartmentId(it),
                "Runbook " + it,
                90,
                List.of(FieldDefinition.of("hours", "Hours", FieldType.NUMBER, true))));
    alice = signedIn(TestData.user(jdbc, it), "author");
    bob = signedIn(TestData.user(jdbc, it), "reviewer");
  }

  private static SignedInUser signedIn(String id, String role) {
    return new SignedInUser(new UserId(id), id, id, Set.of("reader", role), Set.of());
  }

  private static ItemInput input(String title, String hours) {
    return new ItemInput(
        title,
        "Restore from backup",
        Map.of("hours", hours),
        new ItemInput.PolicyInput(Visibility.ORGANIZATION, Classification.INTERNAL, Set.of()));
  }

  @Test
  void createUpdateAndSubmitAreStoredAndAuditedInOneIntactChain() {
    long before = auditLog.last().map(AuditEvent::sequence).orElse(0L);

    ItemId id = commands.create(alice, runbook.id(), input("Core database recovery", "4"));
    commands.update(alice, id, input("Core DB recovery", "6"), 1);
    commands.submit(alice, id);

    ItemDetail detail = reader.get(alice, id);
    assertThat(detail.summary().title()).isEqualTo("Core DB recovery");
    assertThat(detail.summary().status()).isEqualTo(ItemStatus.IN_REVIEW);
    assertThat(detail.revision()).isEqualTo(3);
    assertThat(detail.draft()).map(KnowledgeVersion::fieldValues).contains(Map.of("hours", "6"));
    List<AuditEvent> mine =
        auditLog.allInOrder().stream().filter(event -> event.sequence() > before).toList();
    assertThat(mine)
        .extracting(event -> event.entry().action())
        .containsExactly("ITEM_CREATED", "ITEM_UPDATED", "ITEM_SUBMITTED");
    assertThat(new ChainVerifier().verify(auditLog.allInOrder()).isIntact()).isTrue();
  }

  @Test
  void aStaleRevisionIsRefusedAgainstTheDatabase() {
    ItemId id = commands.create(alice, runbook.id(), input("Title", "4"));
    commands.update(alice, id, input("Second", "5"), 1);

    assertThatThrownBy(() -> commands.update(alice, id, input("Third", "6"), 1))
        .isInstanceOf(StaleItemException.class);
  }

  @Test
  void aDraftIsInTheOwnersListAndHiddenFromColleagues() {
    ItemId id = commands.create(alice, runbook.id(), input("Title", "4"));

    assertThat(reader.list(alice, Optional.empty(), new Paging(0, 100)).items())
        .anyMatch(row -> row.id().equals(id.value().toString()));
    assertThat(reader.list(bob, Optional.empty(), new Paging(0, 100)).items())
        .noneMatch(row -> row.id().equals(id.value().toString()));
    assertThatThrownBy(() -> reader.get(bob, id)).isInstanceOf(NotFound.class);
  }
}
