package rw.ulk.iokms.knowledge.domain;

import java.util.Optional;

/** Stores knowledge items with all their versions (outbound port; spec D1 §3.2). */
public interface KnowledgeItemRepository {

  /**
   * Stores the item and returns it as stored, with its new revision.
   *
   * @throws StaleItemException when the item was changed by someone else since it was loaded
   */
  KnowledgeItem save(KnowledgeItem item);

  Optional<KnowledgeItem> findById(ItemId id);
}
