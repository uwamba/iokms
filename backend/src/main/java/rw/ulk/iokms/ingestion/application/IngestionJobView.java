package rw.ulk.iokms.ingestion.application;

import java.time.Instant;
import java.util.UUID;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.ingestion.domain.StepName;

/**
 * What a user sees about one upload (the contract's {@code IngestionJob}).
 *
 * @param step the step running or last reached; null while queued
 * @param error plain words for the user; null unless it failed
 * @param chunkCount set once it succeeded
 */
public record IngestionJobView(
    UUID id,
    UUID itemId,
    String fileName,
    long sizeBytes,
    IngestionStatus status,
    StepName step,
    int attempts,
    int maxAttempts,
    String error,
    Integer chunkCount,
    Instant createdAt,
    Instant updatedAt) {}
