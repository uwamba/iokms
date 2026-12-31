package rw.ulk.iokms.taxonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class KnowledgeTypeTest {

  private static final DepartmentId IT = DepartmentId.newId();
  private static final FieldDefinition SYSTEM =
      FieldDefinition.of("system", "System", FieldType.TEXT, true);
  private static final FieldDefinition HOURS =
      FieldDefinition.of("recovery_time_hours", "Recovery time in hours", FieldType.NUMBER, true);

  @Test
  void keepsItsValuesAndTrimsTheName() {
    KnowledgeType type =
        KnowledgeType.create(IT, "  Disaster recovery ", 180, List.of(SYSTEM, HOURS));

    assertThat(type.id()).isNotNull();
    assertThat(type.departmentId()).isEqualTo(IT);
    assertThat(type.name()).isEqualTo("Disaster recovery");
    assertThat(type.reviewCycleDays()).isEqualTo(180);
    assertThat(type.fields()).containsExactly(SYSTEM, HOURS);
  }

  @Test
  void mayHaveNoFields() {
    assertThat(KnowledgeType.create(IT, "Note", 365, List.of()).fields()).isEmpty();
  }

  @Test
  void findsAFieldByKey() {
    KnowledgeType type = KnowledgeType.create(IT, "Disaster recovery", 180, List.of(SYSTEM, HOURS));

    assertThat(type.field("recovery_time_hours")).contains(HOURS);
    assertThat(type.field("missing")).isEmpty();
  }

  @Test
  void fieldsCannotBeChangedFromOutside() {
    List<FieldDefinition> fields = new ArrayList<>(List.of(SYSTEM));
    KnowledgeType type = KnowledgeType.create(IT, "Disaster recovery", 180, fields);

    fields.add(HOURS);

    assertThat(type.fields()).containsExactly(SYSTEM);
    assertThatThrownBy(() -> type.fields().add(HOURS))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "  ")
  void rejectsABlankName(String name) {
    assertThatThrownBy(() -> KnowledgeType.create(IT, name, 180, List.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("name must not be blank");
  }

  @ParameterizedTest
  @ValueSource(ints = {0, -1})
  void rejectsAReviewCycleThatIsNotPositive(int days) {
    assertThatThrownBy(() -> KnowledgeType.create(IT, "Policy", days, List.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("reviewCycleDays must be positive: " + days);
  }

  @Test
  void acceptsAReviewCycleOfOneDay() {
    assertThat(KnowledgeType.create(IT, "Policy", 1, List.of()).reviewCycleDays()).isEqualTo(1);
  }

  @Test
  void rejectsDuplicateFieldKeys() {
    FieldDefinition sameKey = FieldDefinition.of("system", "Other label", FieldType.TEXT, false);

    assertThatThrownBy(() -> KnowledgeType.create(IT, "Policy", 30, List.of(SYSTEM, sameKey)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("duplicate field key: system");
  }

  @Test
  void rejectsMissingDepartmentOrFields() {
    assertThatThrownBy(() -> KnowledgeType.create(null, "Policy", 30, List.of()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> KnowledgeType.create(IT, "Policy", 30, null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void theConstructorRebuildsAStoredTypeAndChecksLikeCreate() {
    KnowledgeTypeId id = KnowledgeTypeId.newId();

    KnowledgeType type = new KnowledgeType(id, IT, "Disaster recovery", 180, List.of(SYSTEM));

    assertThat(type.id()).isEqualTo(id);
    assertThat(type.fields()).containsExactly(SYSTEM);
    assertThatThrownBy(() -> new KnowledgeType(null, IT, "X", 1, List.of()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new KnowledgeType(id, IT, " ", 1, List.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void eachTypeGetsItsOwnId() {
    assertThat(KnowledgeType.create(IT, "A", 1, List.of()).id())
        .isNotEqualTo(KnowledgeType.create(IT, "A", 1, List.of()).id());
    assertThatThrownBy(() -> new KnowledgeTypeId(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void departmentIdRejectsNullAndIsUnique() {
    assertThatThrownBy(() -> new DepartmentId(null)).isInstanceOf(NullPointerException.class);
    assertThat(DepartmentId.newId()).isNotEqualTo(DepartmentId.newId());
  }

  @Test
  void theNextReviewIsOneReviewCycleAfterTheDecision() {
    KnowledgeType type = KnowledgeType.create(DepartmentId.newId(), "Runbook", 90, List.of());

    assertThat(type.nextReviewAfter(java.time.Instant.parse("2026-12-30T08:00:00Z")))
        .isEqualTo(java.time.Instant.parse("2027-03-30T08:00:00Z"));
  }
}
