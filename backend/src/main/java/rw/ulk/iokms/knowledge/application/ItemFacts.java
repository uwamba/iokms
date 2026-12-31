package rw.ulk.iokms.knowledge.application;

import java.util.Objects;
import rw.ulk.iokms.access.domain.AccessPolicy;

/**
 * What every chunk of an item carries, whatever its state.
 *
 * @param title the item's title
 * @param policy the item's current access rules
 */
public record ItemFacts(String title, AccessPolicy policy) {

  public ItemFacts {
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(policy, "policy");
  }
}
