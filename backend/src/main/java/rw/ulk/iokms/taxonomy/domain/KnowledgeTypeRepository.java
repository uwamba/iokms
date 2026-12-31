package rw.ulk.iokms.taxonomy.domain;

import java.util.List;
import java.util.Optional;

/** Stores knowledge types with their field definitions (outbound port; spec D1 §3.2). */
public interface KnowledgeTypeRepository {

  KnowledgeType save(KnowledgeType type);

  Optional<KnowledgeType> findById(KnowledgeTypeId id);

  /** The department's types, sorted by name. */
  List<KnowledgeType> findByDepartment(DepartmentId department);

  /** Every type, sorted by name. */
  List<KnowledgeType> findAll();
}
