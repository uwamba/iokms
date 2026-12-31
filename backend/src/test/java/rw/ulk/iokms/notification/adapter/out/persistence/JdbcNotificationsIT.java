package rw.ulk.iokms.notification.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.PublishedItems;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.notification.application.Notification;
import rw.ulk.iokms.notification.application.NotificationKind;
import rw.ulk.iokms.notification.application.NotificationStore;
import rw.ulk.iokms.notification.application.NotificationView;
import rw.ulk.iokms.notification.application.Notifier;
import rw.ulk.iokms.shared.domain.UserId;

@IntegrationTest
@Transactional
@Import(PublishedItems.class)
class JdbcNotificationsIT {

  @Autowired private Notifier notifier;
  @Autowired private NotificationStore store;
  @Autowired private PublishedItems items;
  @Autowired private JdbcTemplate jdbc;

  private UserId alice;
  private UserId bob;
  private UUID item;

  @BeforeEach
  void people() {
    items.freshDepartment();
    UUID department = TestData.department(jdbc);
    alice = new UserId(TestData.user(jdbc, department));
    bob = new UserId(TestData.user(jdbc, department));
    item = items.published("Switch the MX record.").value();
  }

  private void send(UserId to, String message) {
    notifier.send(new Notification(to, NotificationKind.REVIEW_DUE, item, message));
  }

  @Test
  void eachPersonSeesOnlyTheirOwnNotificationsNewestFirst() {
    send(alice, "First");
    jdbc.update("UPDATE notification SET created_at = created_at - interval '1 hour'");
    send(alice, "Second");
    send(bob, "For Bob");

    List<NotificationView> mine = store.newest(alice, 50);

    assertThat(mine).extracting(NotificationView::message).containsExactly("Second", "First");
    assertThat(mine)
        .allSatisfy(n -> {
          assertThat(n.kind()).isEqualTo(NotificationKind.REVIEW_DUE);
          assertThat(n.itemId()).isEqualTo(item);
          assertThat(n.read()).isFalse();
          assertThat(n.createdAt()).isNotNull();
        });
    assertThat(store.unreadCount(alice)).isEqualTo(2);
    assertThat(store.newest(alice, 1))
        .extracting(NotificationView::message)
        .containsExactly("Second");
  }

  @Test
  void markingReadWorksOnlyForTheRecipientAndKeepsTheFirstReadTime() {
    send(alice, "Due");
    UUID id = store.newest(alice, 1).get(0).id();

    assertThat(store.markRead(bob, id)).isFalse();
    assertThat(store.unreadCount(alice)).isEqualTo(1);

    assertThat(store.markRead(alice, id)).isTrue();
    var firstRead =
        jdbc.queryForObject("SELECT read_at FROM notification WHERE id = ?", Object.class, id);
    assertThat(store.markRead(alice, id)).isTrue();

    assertThat(store.unreadCount(alice)).isZero();
    assertThat(store.newest(alice, 1).get(0).read()).isTrue();
    assertThat(
            jdbc.queryForObject("SELECT read_at FROM notification WHERE id = ?", Object.class, id))
        .isEqualTo(firstRead);
    assertThat(store.markRead(alice, UUID.randomUUID())).isFalse();
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void aNotificationIsNeverSentOutsideTheChangeItBelongsTo() {
    Notification due =
        new Notification(new UserId("nobody"), NotificationKind.REVIEW_DUE, UUID.randomUUID(), "x");

    assertThatThrownBy(() -> notifier.send(due))
        .isInstanceOf(IllegalTransactionStateException.class);
  }
}
