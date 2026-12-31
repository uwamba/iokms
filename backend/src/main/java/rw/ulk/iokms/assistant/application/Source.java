package rw.ulk.iokms.assistant.application;

import java.util.UUID;
import rw.ulk.iokms.trust.domain.TrustScore;

/**
 * A passage in the source list (the contract's {@code Passage}): what the answer may cite as {@code
 * [n]}, n being its place in the list.
 *
 * @param id the passage, which is the chunk
 * @param excerpt the start of the passage text
 * @param score its rank, relevance times trust
 */
public record Source(
    UUID id,
    UUID itemId,
    String itemTitle,
    int versionNumber,
    String excerpt,
    double score,
    TrustScore trust) {}
