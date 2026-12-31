package rw.ulk.iokms.knowledge.application;

import java.util.UUID;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The stored keys of versions, which files and chunks refer to. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface VersionKeys {

  /**
   * The key of the item's version with this number.
   *
   * @throws IllegalStateException if there is no such version
   */
  UUID versionId(ItemId item, int number);
}
