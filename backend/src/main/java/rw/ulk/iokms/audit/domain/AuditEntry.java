package rw.ulk.iokms.audit.domain;

import java.util.Objects;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * What happened, before it is placed in the chain.
 *
 * @param actor who did it
 * @param action stable machine name, e.g. {@code ITEM_APPROVED}
 * @param subject what it was done to, e.g. {@code item:6f1c2a9e-...}
 * @param requestId the API request that caused it (spec D6 §3); empty for worker jobs
 */
public record AuditEntry(UserId actor, String action, String subject, String requestId) {

  public AuditEntry {
    Objects.requireNonNull(actor, "actor");
    requireText(action, "action");
    requireText(subject, "subject");
    Objects.requireNonNull(requestId, "requestId");
  }

  private static void requireText(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
  }
}
