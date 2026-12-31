package rw.ulk.iokms.taxonomy.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataKnowledgeTypeRepository extends JpaRepository<KnowledgeTypeEntity, UUID> {

  List<KnowledgeTypeEntity> findByDepartmentIdOrderByName(UUID departmentId);

  List<KnowledgeTypeEntity> findAllByOrderByName();
}
