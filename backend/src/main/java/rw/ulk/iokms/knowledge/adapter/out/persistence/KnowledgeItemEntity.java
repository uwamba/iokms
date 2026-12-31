package rw.ulk.iokms.knowledge.adapter.out.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** Row of {@code knowledge_item}, with its versions. */
@Entity
@Table(name = "knowledge_item")
class KnowledgeItemEntity {

  @Id private UUID id;

  @Column(name = "type_id", nullable = false)
  private UUID typeId;

  @Column(name = "owner_id", nullable = false)
  private String ownerId;

  @Column(nullable = false)
  private String title;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ItemStatus status;

  @Column(name = "published_number", nullable = false)
  private int publishedNumber;

  /**
   * Raised by Hibernate on every update; a concurrent update fails instead of being lost. Null
   * until the row is first stored, which tells Hibernate to insert rather than update.
   */
  @Version private Long revision;

  /** Set on every store; lists show the most recently changed items first. */
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  // Not final: Hibernate replaces the list with its own tracking collection when it loads a row.
  @SuppressWarnings("PMD.ImmutableField")
  @OneToMany(mappedBy = "item", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("number")
  private List<KnowledgeVersionEntity> versions = new ArrayList<>();

  /** For JPA only. */
  protected KnowledgeItemEntity() {}

  static KnowledgeItemEntity newRow(UUID id) {
    KnowledgeItemEntity entity = new KnowledgeItemEntity();
    entity.id = id;
    return entity;
  }

  /**
   * The domain revision: how many times the row was stored. 0 before the first insert, as for a new
   * domain item; Hibernate's version starts at 0 on insert, so the domain revision is one more.
   */
  long revision() {
    return revision == null ? 0 : revision + 1;
  }

  /** Copies the item's state; versions are added or updated, never removed. */
  void copy(KnowledgeItem.Snapshot snapshot) {
    typeId = snapshot.typeId().value();
    ownerId = snapshot.ownerId().value();
    title = snapshot.title();
    updatedAt = Instant.now();
    status = snapshot.status();
    publishedNumber = snapshot.publishedNumber();
    for (KnowledgeVersion version : snapshot.versions()) {
      versions.stream()
          .filter(row -> row.number() == version.number())
          .findFirst()
          .ifPresentOrElse(
              row -> row.copy(version),
              () -> versions.add(KnowledgeVersionEntity.from(version, this)));
    }
  }

  KnowledgeItem toDomain() {
    return KnowledgeItem.restore(
        new KnowledgeItem.Snapshot(
            new ItemId(id),
            new KnowledgeTypeId(typeId),
            new UserId(ownerId),
            title,
            status,
            publishedNumber,
            versions.stream().map(KnowledgeVersionEntity::toDomain).toList(),
            revision()));
  }
}
