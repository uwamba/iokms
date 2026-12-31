package rw.ulk.iokms.notification.application;

import java.time.Instant;
import java.util.UUID;

/** One notification as its recipient sees it. */
public record NotificationView(
    UUID id, NotificationKind kind, UUID itemId, String message, Instant createdAt, boolean read) {}
