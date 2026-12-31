package rw.ulk.iokms.taxonomy.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.application.TypeInput.FieldInput;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

class TypeAdminTest {

  private static final SignedInUser ADMIN =
      new SignedInUser(new UserId("kc-gina"), "gina", "Gina", Set.of("admin"), Set.of());
  private static final SignedInUser AUTHOR =
      new SignedInUser(new UserId("kc-alice"), "alice", "Alice", Set.of("author"), Set.of());
  private static final DepartmentId IT = DepartmentId.newId();

  private final Map<KnowledgeTypeId, KnowledgeType> stored = new HashMap<>();
  private final List<DepartmentSummary> departmentList = new ArrayList<>();

  private final KnowledgeTypeRepository types =
      new KnowledgeTypeRepository() {
        @Override
        public KnowledgeType save(KnowledgeType type) {
          stored.put(type.id(), type);
          return type;
        }

        @Override
        public Optional<KnowledgeType> findById(KnowledgeTypeId id) {
          return Optional.ofNullable(stored.get(id));
        }

        @Override
        public List<KnowledgeType> findByDepartment(DepartmentId department) {
          return List.of();
        }

        @Override
        public List<KnowledgeType> findAll() {
          return List.copyOf(stored.values());
        }
      };

  private final Departments departments =
      new Departments() {
        @Override
        public List<DepartmentSummary> all() {
          return departmentList;
        }

        @Override
        public boolean exists(DepartmentId id) {
          return IT.equals(id);
        }
      };

  private final AuditRecorder audit = mock(AuditRecorder.class);
  private final TypeAdmin admin = new TypeAdmin(types, departments, audit);

  private static TypeInput runbook(String label, FieldInput... more) {
    List<FieldInput> fields = new ArrayList<>();
    fields.add(new FieldInput("hours", label, "NUMBER", true, List.of()));
    fields.addAll(List.of(more));
    return new TypeInput(" Runbook ", 90, fields);
  }

  @Test
  void anAdminCreatesATypeForADepartment() {
    KnowledgeType created = admin.create(ADMIN, IT, runbook("Recovery time"));

    assertThat(created.departmentId()).isEqualTo(IT);
    assertThat(created.name()).isEqualTo("Runbook");
    assertThat(created.reviewCycleDays()).isEqualTo(90);
    assertThat(created.fields())
        .containsExactly(FieldDefinition.of("hours", "Recovery time", FieldType.NUMBER, true));
    assertThat(stored).containsKey(created.id());
    verify(audit).record(ADMIN.id(), "TYPE_CREATED", "type:" + created.id().value());
  }

  @Test
  void anUpdateRenamesLabelsAddsFieldsAndKeepsTheIdAndDepartment() {
    KnowledgeType created = admin.create(ADMIN, IT, runbook("Recovery time"));

    KnowledgeType updated =
        admin.update(
            ADMIN,
            created.id(),
            runbook(
                "Hours to recover", new FieldInput("tested_on", "Tested", "DATE", false, null)));

    assertThat(updated.id()).isEqualTo(created.id());
    assertThat(updated.departmentId()).isEqualTo(IT);
    assertThat(updated.fields())
        .extracting(FieldDefinition::label)
        .containsExactly("Hours to recover", "Tested");
    assertThat(stored.get(created.id())).isEqualTo(updated);
    verify(audit).record(ADMIN.id(), "TYPE_UPDATED", "type:" + created.id().value());
  }

  @Test
  void anUpdateThatChangesAKeyIsRefusedAndNothingIsStored() {
    KnowledgeType created = admin.create(ADMIN, IT, runbook("Recovery time"));
    TypeInput renamed =
        new TypeInput("Runbook", 90, List.of(new FieldInput("rto", "RTO", "NUMBER", true, null)));

    assertThatThrownBy(() -> admin.update(ADMIN, created.id(), renamed))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(
                        new FieldError("fields[0].key", "cannot change once items may use it")));
    assertThat(stored.get(created.id())).isEqualTo(created);
  }

  @Test
  void anInvalidNewTypeIsRefusedWithAllItsErrors() {
    assertThatThrownBy(() -> admin.create(ADMIN, IT, new TypeInput("", 0, List.of())))
        .isInstanceOfSatisfying(
            InvalidFieldValues.class,
            e ->
                assertThat(e.errors())
                    .extracting(FieldError::field)
                    .containsExactly("name", "reviewCycleDays"));
    assertThat(stored).isEmpty();
    verifyNoInteractions(audit);
  }

  @Test
  void anUnknownDepartmentOrTypeIsNotFound() {
    assertThatThrownBy(() -> admin.create(ADMIN, DepartmentId.newId(), runbook("x")))
        .isInstanceOf(NotFound.class);
    assertThatThrownBy(() -> admin.update(ADMIN, KnowledgeTypeId.newId(), runbook("x")))
        .isInstanceOf(NotFound.class);
  }

  @Test
  void onlyAdminsMayDoAnyOfIt() {
    assertThatThrownBy(() -> admin.create(AUTHOR, IT, runbook("x")))
        .isInstanceOf(Forbidden.class)
        .hasMessage("Only administrators can do this");
    assertThatThrownBy(() -> admin.update(AUTHOR, KnowledgeTypeId.newId(), runbook("x")))
        .isInstanceOf(Forbidden.class);
    assertThatThrownBy(() -> admin.departments(AUTHOR)).isInstanceOf(Forbidden.class);
    assertThat(stored).isEmpty();
  }

  @Test
  void theDepartmentListComesFromTheDirectory() {
    departmentList.add(new DepartmentSummary(IT.value(), "IT", 2));

    assertThat(admin.departments(ADMIN))
        .containsExactly(new DepartmentSummary(IT.value(), "IT", 2));
  }
}
