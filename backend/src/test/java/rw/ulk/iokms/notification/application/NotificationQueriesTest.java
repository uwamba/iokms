package rw.ulk.iokms.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.shared.domain.UserId;

class NotificationQueriesTest {

  private static final SignedInUser ALICE =
      new SignedInUser(new UserId("kc-alice"), "alice", "Alice", Set.of("reader"), Set.of());

  /** Remembers what it was asked and answers with fixed rows. */
  private static final class FakeStore implements NotificationStore {
    final List<String> calls = new ArrayList<>();
    final List<NotificationView> rows = new ArrayList<>();
    boolean found = true;

    @Override
    public List<NotificationView> newest(UserId recipient, int limit) {
      calls.add("newest " + recipient.value() + " " + limit);
      return rows;
    }

    @Override
    public int unreadCount(UserId recipient) {
      calls.add("unread " + recipient.value());
      return 3;
    }

    @Override
    public boolean markRead(UserId recipient, UUID id) {
      calls.add("read " + recipient.value() + " " + id);
      return found;
    }
  }

  private final FakeStore store = new FakeStore();
  private final NotificationQueries queries = new NotificationQueries(store);

  @Test
  void theInboxShowsTheUsersOwnNewestNotificationsAndTheirUnreadCount() {
    NotificationView due =
        new NotificationView(
            UUID.randomUUID(),
            NotificationKind.REVIEW_DUE,
            UUID.randomUUID(),
            "\"Mail\" is due for review.",
            Instant.parse("2026-12-31T00:00:05Z"),
            false);
    store.rows.add(due);

    Inbox inbox = queries.inbox(ALICE);

    assertThat(inbox.unread()).isEqualTo(3);
    assertThat(inbox.items()).containsExactly(due);
    assertThat(store.calls).containsExactly("unread kc-alice", "newest kc-alice 50");
  }

  @Test
  void markingReadAsksOnlyForTheUsersOwnNotification() {
    UUID id = UUID.randomUUID();

    queries.markRead(ALICE, id);

    assertThat(store.calls).containsExactly("read kc-alice " + id);
  }

  @Test
  void someoneElsesOrAMissingNotificationIsNotFound() {
    store.found = false;
    UUID id = UUID.randomUUID();

    assertThatThrownBy(() -> queries.markRead(ALICE, id))
        .isInstanceOf(NotFound.class)
        .hasMessageContaining(id.toString());
  }

  @Test
  void aNotificationNeedsARecipientKindItemAndMessage() {
    UserId bob = new UserId("kc-bob");
    UUID item = UUID.randomUUID();

    assertThat(new Notification(bob, NotificationKind.REVIEW_DUE, item, "Due.").message())
        .isEqualTo("Due.");
    for (String message : new String[] {null, "", "  "}) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new Notification(bob, NotificationKind.REVIEW_DUE, item, message))
          .withMessage("message must not be blank");
    }
  }

  @Test
  void theInboxKeepsItsOwnCopyOfTheList() {
    List<NotificationView> items = new ArrayList<>();
    Inbox inbox = new Inbox(0, items);
    items.add(
        new NotificationView(
            UUID.randomUUID(),
            NotificationKind.REVIEW_DUE,
            UUID.randomUUID(),
            "x",
            Instant.EPOCH,
            true));

    assertThat(inbox.items()).isEmpty();
  }
}
