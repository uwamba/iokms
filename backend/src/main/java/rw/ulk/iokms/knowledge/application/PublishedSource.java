package rw.ulk.iokms.knowledge.application;

import java.util.List;
import java.util.Optional;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Read access to item content, for the modules that index and search it. */
public interface PublishedSource {

  /**
   * The item's live published version, also while a newer draft of it is being written; none once
   * archived. Empty when the item has none, so nothing of it may be searchable.
   */
  Optional<PublishedContent> published(ItemId item);

  /** Every item that has a live published version. */
  List<ItemId> publishedItems();

  /** The item's title and current access rules, published or not; empty if there is no item. */
  Optional<ItemFacts> facts(ItemId item);
}
