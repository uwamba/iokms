package rw.ulk.iokms.notification.application;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.shared.domain.NotFound;

/** The signed-in user's own notifications; nobody sees anyone else's. */
@Service
public class NotificationQueries {

  /** Enough for the bell menu; older ones stay stored. */
  static final int SHOWN = 50;

  private final NotificationStore store;

  public NotificationQueries(NotificationStore store) {
    this.store = store;
  }

  @Transactional(readOnly = true)
  public Inbox inbox(SignedInUser user) {
    return new Inbox(store.unreadCount(user.id()), store.newest(user.id(), SHOWN));
  }

  /**
   * @throws NotFound when the user has no such notification, also when it is someone else's
   */
  @Transactional
  public void markRead(SignedInUser user, UUID id) {
    if (!store.markRead(user.id(), id)) {
      throw new NotFound("Notification " + id);
    }
  }
}
