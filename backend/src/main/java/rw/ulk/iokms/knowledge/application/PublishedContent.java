package rw.ulk.iokms.knowledge.application;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * The live version of a published item, as the ingestion pipeline reads it (spec D3 §3).
 *
 * @param item the item
 * @param versionId the stored version's key, which chunks refer to
 * @param versionNumber the published version's number
 * @param title the item's title
 * @param content the version's text
 * @param fieldValues the version's field values
 * @param policy the item's access rules, copied onto every chunk
 */
public record PublishedContent(
    ItemId item,
    UUID versionId,
    int versionNumber,
    String title,
    String content,
    Map<String, String> fieldValues,
    AccessPolicy policy) {

  public PublishedContent {
    Objects.requireNonNull(item, "item");
    Objects.requireNonNull(versionId, "versionId");
    Objects.requireNonNull(title, "title");
    Objects.requireNonNull(content, "content");
    fieldValues = Map.copyOf(Objects.requireNonNull(fieldValues, "fieldValues"));
    Objects.requireNonNull(policy, "policy");
  }
}
