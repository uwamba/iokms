package rw.ulk.iokms.audit.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataAuditEventRepository extends JpaRepository<AuditEventEntity, Long> {

  Optional<AuditEventEntity> findFirstByOrderBySequenceDesc();

  List<AuditEventEntity> findAllByOrderBySequenceAsc();
}
