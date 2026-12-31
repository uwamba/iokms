package rw.ulk.iokms.knowledge.application;

import java.util.List;

/**
 * One page of an item list.
 *
 * @param total how many items match in all pages
 */
public record ItemPage(List<ItemSummary> items, long total) {

  public ItemPage {
    items = List.copyOf(items);
  }
}
