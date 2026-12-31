package rw.ulk.iokms.notification.application;

import java.util.List;

/**
 * The newest notifications of one person.
 *
 * @param unread how many of all their notifications are unread, also beyond {@code items}
 */
public record Inbox(int unread, List<NotificationView> items) {

  public Inbox {
    items = List.copyOf(items);
  }
}
