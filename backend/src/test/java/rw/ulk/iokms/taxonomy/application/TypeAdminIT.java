package rw.ulk.iokms.taxonomy.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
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
import rw.ulk.iokms.knowledge.application.ItemCommands;
import rw.ulk.iokms.knowledge.application.ItemInput;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.application.TypeInput.FieldInput;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/** Types defined by an administrator on the real database, then used by an author at once. */
@IntegrationTest
@Transactional
class TypeAdminIT {

  private static final SignedInUser ADMIN =
      new SignedInUser(new UserId("admin-it"), "gina", "Gina", Set.of("admin"), Set.of());

  @Autowired private TypeAdmin admin;
  @Autowired private KnowledgeTypeRepository types;
  @Autowired private ItemCommands items;
  @Autowired private JdbcTemplate jdbc;

  private UUID department;

  @BeforeEach
  void department() {
    department = TestData.department(jdbc);
  }

  private static TypeInput runbook(String hoursLabel, FieldInput... more) {
    List<FieldInput> fields =
        new ArrayList<>(
            List.of(new FieldInput("recovery_time_hours", hoursLabel, "NUMBER", true, null)));
    fields.addAll(List.of(more));
    return new TypeInput("Disaster recovery", 180, fields);
  }

  private DepartmentSummary listed() {
    return admin.departments(ADMIN).stream()
        .filter(d -> d.id().equals(department))
        .findFirst()
        .orElseThrow();
  }

  @Test
  void aNewTypeIsStoredCountedForItsDepartmentAndUsableByAnAuthorAtOnce() {
    assertThat(listed().typeCount()).isZero();

    KnowledgeType created = admin.create(ADMIN, new DepartmentId(department), runbook("Hours"));

    assertThat(types.findById(created.id())).contains(created);
    assertThat(listed().typeCount()).isEqualTo(1);
    assertThat(listed().name()).isEqualTo("Dept " + department);

    SignedInUser author =
        new SignedInUser(
            new UserId(TestData.user(jdbc, department)), "a", "A", Set.of("author"), Set.of());
    ItemInput.PolicyInput policy =
        new ItemInput.PolicyInput(Visibility.DEPARTMENT, Classification.INTERNAL, Set.of());
    assertThat(
            items.create(
                author,
                created.id(),
                new ItemInput("Core DB", "Restore", Map.of("recovery_time_hours", "4"), policy)))
        .isNotNull();
    assertThatThrownBy(() ->
            items.create(
                author,
                created.id(),
                new ItemInput("Core DB", "Restore", Map.of("recovery_time_hours", "four"), policy)))
        .isInstanceOf(InvalidFieldValues.class);
  }

  @Test
  void anUpdateIsStoredAndAChangedKeyIsRefusedOnTheRealType() {
    KnowledgeType created = admin.create(ADMIN, new DepartmentId(department), runbook("Hours"));

    admin.update(
        ADMIN,
        created.id(),
        runbook(
            "Hours to recover", new FieldInput("tier", "Tier", "CHOICE", false, List.of("Gold"))));

    KnowledgeType stored = types.findById(created.id()).orElseThrow();
    assertThat(stored.fields()).hasSize(2);
    assertThat(stored.fields().get(0).label()).isEqualTo("Hours to recover");
    assertThat(stored.fields().get(1).choices()).containsExactly("Gold");

    TypeInput renamed =
        new TypeInput(
            "Disaster recovery", 180, List.of(new FieldInput("rto", "RTO", "NUMBER", true, null)));
    assertThatThrownBy(() -> admin.update(ADMIN, created.id(), renamed))
        .isInstanceOf(InvalidFieldValues.class);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE subject = ? AND action LIKE 'TYPE_%'",
                Integer.class, "type:" + created.id().value()))
        .isEqualTo(2);
  }
}
