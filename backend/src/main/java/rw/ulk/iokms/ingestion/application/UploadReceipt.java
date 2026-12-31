package rw.ulk.iokms.ingestion.application;

import java.util.UUID;

/**
 * The answer to an upload (spec D4 §3): the file is stored and its job queued.
 *
 * @param jobId where to follow the job ({@code GET /api/ingestions/{jobId}})
 * @param fileId the stored file
 * @param fileName the name it was stored under
 */
public record UploadReceipt(UUID jobId, UUID fileId, String fileName) {}
