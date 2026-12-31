package rw.ulk.iokms.notification.application;

import java.util.Objects;
import java.util.UUID;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * A message for one person about one item.
 *
 * @param itemId the item it is about, so the app can link to it
 */
public record Notification(UserId recipient, NotificationKind kind, UUID itemId, String message) {

  public Notification {
    Objects.requireNonNull(recipient, "recipient");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(itemId, "itemId");
    if (message == null || message.isBlank()) {
      throw new IllegalArgumentException("message must not be blank");
    }
  }
}
