package rw.ulk.iokms.notification.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.notification.application.Notification;
import rw.ulk.iokms.notification.application.NotificationKind;
import rw.ulk.iokms.notification.application.NotificationStore;
import rw.ulk.iokms.notification.application.NotificationView;
import rw.ulk.iokms.notification.application.Notifier;
import rw.ulk.iokms.shared.domain.UserId;

/** Notifications kept in the {@code notification} table and shown in the app. */
@Component
class JdbcNotifications implements Notifier, NotificationStore {

  private static final String INSERT =
      """
      INSERT INTO notification (id, recipient_id, kind, item_id, message, created_at)
      VALUES (:id, :recipient, :kind, :item, :message, now())
      """;

  private static final String NEWEST =
      """
      SELECT id, kind, item_id, message, created_at, read_at IS NOT NULL AS read
      FROM notification WHERE recipient_id = :recipient
      ORDER BY created_at DESC, id LIMIT :limit
      """;

  private static final String UNREAD =
      "SELECT count(*) FROM notification WHERE recipient_id = :recipient AND read_at IS NULL";

  private static final String MARK_READ =
      """
      UPDATE notification SET read_at = COALESCE(read_at, now())
      WHERE id = :id AND recipient_id = :recipient
      """;

  private static final String RECIPIENT = "recipient";

  private final NamedParameterJdbcTemplate jdbc;

  JdbcNotifications(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void send(Notification notification) {
    jdbc.update(
        INSERT,
        new MapSqlParameterSource()
            .addValue("id", UUID.randomUUID())
            .addValue(RECIPIENT, notification.recipient().value())
            .addValue("kind", notification.kind().name())
            .addValue("item", notification.itemId())
            .addValue("message", notification.message()));
  }

  @Override
  public List<NotificationView> newest(UserId recipient, int limit) {
    return jdbc.query(
        NEWEST,
        new MapSqlParameterSource().addValue(RECIPIENT, recipient.value()).addValue("limit", limit),
        (row, number) -> view(row));
  }

  @Override
  public int unreadCount(UserId recipient) {
    Integer count =
        jdbc.queryForObject(
            UNREAD, new MapSqlParameterSource(RECIPIENT, recipient.value()), Integer.class);
    return count == null ? 0 : count;
  }

  @Override
  public boolean markRead(UserId recipient, UUID id) {
    return jdbc.update(
            MARK_READ,
            new MapSqlParameterSource().addValue("id", id).addValue(RECIPIENT, recipient.value()))
        > 0;
  }

  private static NotificationView view(ResultSet row) throws SQLException {
    return new NotificationView(
        row.getObject("id", UUID.class),
        NotificationKind.valueOf(row.getString("kind")),
        row.getObject("item_id", UUID.class),
        row.getString("message"),
        row.getObject("created_at", Timestamp.class).toInstant(),
        row.getBoolean("read"));
  }
}
