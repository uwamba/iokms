package rw.ulk.iokms.audit.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import rw.ulk.iokms.audit.domain.AuditEntry;
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.shared.domain.UserId;

/** Row of {@code audit_event}; Hibernate never updates it, and the database refuses to. */
@Entity
@Immutable
@Table(name = "audit_event")
class AuditEventEntity {

  @Id private long sequence;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "actor_id", nullable = false)
  private String actorId;

  @Column(nullable = false)
  private String action;

  @Column(nullable = false)
  private String subject;

  @Column(name = "request_id", nullable = false)
  private String requestId;

  @Column(name = "prev_hash", nullable = false)
  private String prevHash;

  @Column(nullable = false, columnDefinition = "char(64)")
  private String hash;

  /** For JPA only. */
  protected AuditEventEntity() {}

  static AuditEventEntity from(AuditEvent event) {
    AuditEventEntity entity = new AuditEventEntity();
    entity.sequence = event.sequence();
    entity.occurredAt = event.occurredAt();
    entity.actorId = event.entry().actor().value();
    entity.action = event.entry().action();
    entity.subject = event.entry().subject();
    entity.requestId = event.entry().requestId();
    entity.prevHash = event.prevHash();
    entity.hash = event.hash();
    return entity;
  }

  AuditEvent toDomain() {
    AuditEntry entry = new AuditEntry(new UserId(actorId), action, subject, requestId);
    return new AuditEvent(sequence, occurredAt, entry, prevHash, hash);
  }
}
