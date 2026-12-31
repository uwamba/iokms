package rw.ulk.iokms.knowledge.application;

import java.util.Objects;
import java.util.UUID;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The version an owner is writing, which new files are added to.
 *
 * @param item the item
 * @param versionId the stored version's key
 * @param number the version's number
 */
public record DraftVersion(ItemId item, UUID versionId, int number) {

  public DraftVersion {
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(versionId, "versionId");
  }
}
