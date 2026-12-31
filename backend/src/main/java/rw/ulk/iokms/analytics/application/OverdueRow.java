package rw.ulk.iokms.analytics.application;

import java.time.Instant;
import java.util.UUID;

/** An item due for review, as stored. */
public record OverdueRow(UUID id, String title, String ownerName, Instant dueAt) {}
