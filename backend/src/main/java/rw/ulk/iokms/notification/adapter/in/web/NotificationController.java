package rw.ulk.iokms.notification.adapter.in.web;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.notification.application.Inbox;
import rw.ulk.iokms.notification.application.NotificationQueries;

/** The bell menu: the signed-in user's own notifications. */
@RestController
class NotificationController {

  private final NotificationQueries queries;

  NotificationController(NotificationQueries queries) {
    this.queries = queries;
  }

  @GetMapping("/api/notifications")
  Inbox inbox(SignedInUser user) {
    return queries.inbox(user);
  }

  @PostMapping("/api/notifications/{id}/read")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void markRead(SignedInUser user, @PathVariable UUID id) {
    queries.markRead(user, id);
  }
}
