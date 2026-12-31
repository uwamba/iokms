package rw.ulk.iokms.audit.application;

import java.time.Instant;

/**
 * One audit entry as the administration screen lists it.
 *
 * @param actorName the actor's display name; null for the system or a name not yet known
 * @param requestId empty for what the worker did on its own
 */
public record AuditEventView(
    long sequence,
    Instant occurredAt,
    String actor,
    String actorName,
    String action,
    String subject,
    String requestId) {}
