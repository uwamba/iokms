package rw.ulk.iokms.knowledge.application;

import java.util.Optional;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Port to each item's access policy (the {@code access_policy} table). */
public interface ItemPolicies {

  /**
   * Stores or replaces the item's policy. The policy's owner department is not stored: it is always
   * the department of the item's type.
   */
  void save(ItemId item, AccessPolicy policy);

  /** The item's policy, with its type's department as owner department. */
  Optional<AccessPolicy> find(ItemId item);
}
