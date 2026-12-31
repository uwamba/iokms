package rw.ulk.iokms.taxonomy.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** Row of {@code knowledge_type}. */
@Entity
@Table(name = "knowledge_type")
class KnowledgeTypeEntity {

  @Id private UUID id;

  @Column(name = "department_id", nullable = false)
  private UUID departmentId;

  @Column(nullable = false)
  private String name;

  @Column(name = "review_cycle_days", nullable = false)
  private int reviewCycleDays;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "field_schema", nullable = false)
  private List<FieldJson> fieldSchema;

  /** For JPA only. */
  protected KnowledgeTypeEntity() {}

  static KnowledgeTypeEntity from(KnowledgeType type) {
    KnowledgeTypeEntity entity = new KnowledgeTypeEntity();
    entity.id = type.id().value();
    entity.departmentId = type.departmentId().value();
    entity.name = type.name();
    entity.reviewCycleDays = type.reviewCycleDays();
    entity.fieldSchema = type.fields().stream().map(FieldJson::from).toList();
    return entity;
  }

  KnowledgeType toDomain() {
    return new KnowledgeType(
        new KnowledgeTypeId(id),
        new DepartmentId(departmentId),
        name,
        reviewCycleDays,
        fieldSchema.stream().map(FieldJson::toDomain).toList());
  }
}
