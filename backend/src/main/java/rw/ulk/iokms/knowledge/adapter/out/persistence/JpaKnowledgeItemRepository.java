package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.util.Optional;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.knowledge.domain.StaleItemException;

/**
 * Stores knowledge items and their versions in PostgreSQL.
 *
 * <p>Optimistic locking in two places: the revision the item was loaded with must still be the
 * stored one, and Hibernate's {@code @Version} catches a concurrent update between that check and
 * the write. Both end as {@link StaleItemException}.
 */
@Component
class JpaKnowledgeItemRepository implements KnowledgeItemRepository {

  private final SpringDataKnowledgeItemRepository rows;

  JpaKnowledgeItemRepository(SpringDataKnowledgeItemRepository rows) {
    this.rows = rows;
  }

  @Override
  @Transactional
  public KnowledgeItem save(KnowledgeItem item) {
    KnowledgeItem.Snapshot snapshot = item.snapshot();
    KnowledgeItemEntity row =
        rows.findById(snapshot.id().value())
            .orElseGet(() -> KnowledgeItemEntity.newRow(snapshot.id().value()));
    if (row.revision() != snapshot.revision()) {
      throw new StaleItemException(snapshot.id(), snapshot.revision());
    }
    row.copy(snapshot);
    try {
      return rows.saveAndFlush(row).toDomain();
    } catch (OptimisticLockingFailureException e) {
      StaleItemException stale = new StaleItemException(snapshot.id(), snapshot.revision());
      stale.initCause(e);
      throw stale;
    }
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<KnowledgeItem> findById(ItemId id) {
    return rows.findById(id.value()).map(KnowledgeItemEntity::toDomain);
  }
}
