package rw.ulk.iokms.taxonomy.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/** Stores knowledge types in PostgreSQL; field definitions go into a jsonb column. */
@Component
class JpaKnowledgeTypeRepository implements KnowledgeTypeRepository {

  private final SpringDataKnowledgeTypeRepository rows;

  JpaKnowledgeTypeRepository(SpringDataKnowledgeTypeRepository rows) {
    this.rows = rows;
  }

  @Override
  @Transactional
  public KnowledgeType save(KnowledgeType type) {
    return rows.saveAndFlush(KnowledgeTypeEntity.from(type)).toDomain();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<KnowledgeType> findById(KnowledgeTypeId id) {
    return rows.findById(id.value()).map(KnowledgeTypeEntity::toDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public List<KnowledgeType> findByDepartment(DepartmentId department) {
    return rows.findByDepartmentIdOrderByName(department.value()).stream()
        .map(KnowledgeTypeEntity::toDomain)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<KnowledgeType> findAll() {
    return rows.findAllByOrderByName().stream().map(KnowledgeTypeEntity::toDomain).toList();
  }
}
