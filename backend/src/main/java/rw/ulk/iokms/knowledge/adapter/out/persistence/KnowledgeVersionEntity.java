package rw.ulk.iokms.knowledge.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;

/** Row of {@code knowledge_version}. */
@Entity
@Table(name = "knowledge_version")
class KnowledgeVersionEntity {

  @Id private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "item_id")
  private KnowledgeItemEntity item;

  @Column(nullable = false)
  private int number;

  @Column(nullable = false)
  private String content;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private Map<String, String> fields;

  @Column(name = "content_hash", nullable = false, columnDefinition = "char(64)")
  private String contentHash;

  /** For JPA only. */
  protected KnowledgeVersionEntity() {}

  static KnowledgeVersionEntity from(KnowledgeVersion version, KnowledgeItemEntity item) {
    KnowledgeVersionEntity entity = new KnowledgeVersionEntity();
    entity.id = UUID.randomUUID();
    entity.item = item;
    entity.number = version.number();
    entity.copy(version);
    return entity;
  }

  int number() {
    return number;
  }

  /** Takes the content of a draft that was updated; the number never changes. */
  void copy(KnowledgeVersion version) {
    content = version.content();
    fields = version.fieldValues();
    contentHash = version.contentHash();
  }

  KnowledgeVersion toDomain() {
    return new KnowledgeVersion(number, content, fields, contentHash);
  }
}
