package rw.ulk.iokms.knowledge.application;

import java.time.Instant;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/**
 * One row of an item list ({@code ItemSummary} in {@code docs/api-contract.md}), with the names a
 * list shows instead of ids.
 */
public record ItemSummary(
    String id,
    String title,
    String typeId,
    String typeName,
    ItemStatus status,
    String ownerId,
    String ownerName,
    Instant updatedAt) {}
