package rw.ulk.iokms.notification.application;

import java.util.List;
import java.util.UUID;
import rw.ulk.iokms.shared.domain.UserId;

/** Where notifications are kept for the app. */
public interface NotificationStore {

  /** The recipient's newest notifications first. */
  List<NotificationView> newest(UserId recipient, int limit);

  int unreadCount(UserId recipient);

  /**
   * Marks it read; reading it again changes nothing.
   *
   * @return false if the recipient has no such notification
   */
  boolean markRead(UserId recipient, UUID id);
}
