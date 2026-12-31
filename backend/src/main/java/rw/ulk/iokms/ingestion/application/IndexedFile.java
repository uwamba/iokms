package rw.ulk.iokms.ingestion.application;

import java.util.Objects;
import java.util.UUID;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * A file whose chunks are stored, with what every chunk carries.
 *
 * @param versionId the version the file was added to
 * @param versionNumber its number: the chunks are searchable once this version is published
 * @param policy the item's access rules, copied onto every chunk
 * @param model the embedding model that made the vectors
 */
public record IndexedFile(
    ItemId item,
    UUID versionId,
    UUID fileId,
    int versionNumber,
    AccessPolicy policy,
    String model) {

  public IndexedFile {
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(versionId, "versionId");
    Objects.requireNonNull(fileId, "fileId");
    Objects.requireNonNull(policy, "policy");
    Objects.requireNonNull(model, "model");
  }
}
