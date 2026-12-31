package rw.ulk.iokms.audit.adapter.out.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.audit.domain.AuditLog;

/**
 * The audit log in PostgreSQL. Events are inserted with {@code persist}, never merged, so an
 * existing sequence number is refused by the primary key instead of being overwritten.
 */
@Component
class JpaAuditLog implements AuditLog {

  /** Key of the PostgreSQL advisory lock that serializes appends; any fixed number works. */
  static final long APPEND_LOCK = 0x10_C4A1L;

  private final EntityManager entityManager;
  private final SpringDataAuditEventRepository rows;

  JpaAuditLog(EntityManager entityManager, SpringDataAuditEventRepository rows) {
    this.entityManager = entityManager;
    this.rows = rows;
  }

  @Override
  @Transactional
  public void append(AuditEvent event) {
    try {
      entityManager.persist(AuditEventEntity.from(event));
      entityManager.flush();
    } catch (PersistenceException e) {
      throw new IllegalStateException(
          "audit event " + event.sequence() + " could not be appended", e);
    }
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void lockForAppend() {
    // Released by PostgreSQL itself when the transaction ends, committed or not
    entityManager
        .createNativeQuery("SELECT 1 FROM pg_advisory_xact_lock(?1)")
        .setParameter(1, APPEND_LOCK)
        .getSingleResult();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<AuditEvent> last() {
    return rows.findFirstByOrderBySequenceDesc().map(AuditEventEntity::toDomain);
  }

  @Override
  @Transactional(readOnly = true)
  public List<AuditEvent> allInOrder() {
    return rows.findAllByOrderBySequenceAsc().stream().map(AuditEventEntity::toDomain).toList();
  }
}
