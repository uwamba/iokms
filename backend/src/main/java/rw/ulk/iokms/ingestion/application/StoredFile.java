package rw.ulk.iokms.ingestion.application;

import java.util.Objects;
import java.util.UUID;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * A file added to an item. The original stays on the file server; this is its record.
 *
 * @param id the file's key in the database
 * @param item the item it belongs to
 * @param versionId the version it was added to; it belongs to every later version too
 * @param versionNumber that version's number
 * @param key where the file server keeps it
 * @param fileName the name shown to users, made safe
 * @param mediaType the type found from the content, for example {@code application/pdf}
 * @param sizeBytes its size
 * @param sha256 its SHA-256, as hex, to spot changes and duplicates
 * @param uploadedBy who added it
 */
public record StoredFile(
    UUID id,
    ItemId item,
    UUID versionId,
    int versionNumber,
    String key,
    String fileName,
    String mediaType,
    long sizeBytes,
    String sha256,
    UserId uploadedBy) {

  public StoredFile {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(versionId, "versionId");
    Objects.requireNonNull(key, "key");
    Objects.requireNonNull(fileName, "fileName");
    Objects.requireNonNull(mediaType, "mediaType");
    Objects.requireNonNull(sha256, "sha256");
    Objects.requireNonNull(uploadedBy, "uploadedBy");
  }
}
