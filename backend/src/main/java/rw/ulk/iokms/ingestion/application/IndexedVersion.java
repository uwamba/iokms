package rw.ulk.iokms.ingestion.application;

import java.util.Objects;
import java.util.UUID;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The version whose chunks are stored, with what every chunk carries.
 *
 * @param item the item
 * @param versionId the published version
 * @param versionNumber its number: the item's files of this version and earlier become searchable
 * @param policy the access rules copied onto every chunk
 * @param model the embedding model that made the vectors
 */
public record IndexedVersion(
    ItemId item, UUID versionId, int versionNumber, AccessPolicy policy, String model) {

  public IndexedVersion {
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(versionId, "versionId");
    Objects.requireNonNull(policy, "policy");
    Objects.requireNonNull(model, "model");
  }
}
