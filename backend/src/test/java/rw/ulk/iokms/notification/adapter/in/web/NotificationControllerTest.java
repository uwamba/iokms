package rw.ulk.iokms.notification.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import rw.ulk.iokms.TestTokens;
import rw.ulk.iokms.notification.application.Inbox;
import rw.ulk.iokms.notification.application.NotificationKind;
import rw.ulk.iokms.notification.application.NotificationQueries;
import rw.ulk.iokms.notification.application.NotificationView;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.NotFound;

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
class NotificationControllerTest {

  private static final UUID ID = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000031");
  private static final UUID ITEM = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000032");

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private NotificationQueries queries;

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "alice", "reader", "author");
  }

  @Test
  void theInboxAnswersTheUnreadCountAndTheNotifications() throws Exception {
    when(queries.inbox(argThat(user -> user.username().equals("alice"))))
        .thenReturn(
            new Inbox(
                1,
                List.of(
                    new NotificationView(
                        ID,
                        NotificationKind.REVIEW_DUE,
                        ITEM,
                        "\"Mail server failover\" is due for review.",
                        Instant.parse("2026-12-31T00:00:05Z"),
                        false))));

    mvc.perform(as("alice", get("/api/notifications")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.unread").value(1))
        .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
        .andExpect(jsonPath("$.items[0].kind").value("REVIEW_DUE"))
        .andExpect(jsonPath("$.items[0].itemId").value(ITEM.toString()))
        .andExpect(
            jsonPath("$.items[0].message").value("\"Mail server failover\" is due for review."))
        .andExpect(jsonPath("$.items[0].createdAt").value("2026-12-31T00:00:05Z"))
        .andExpect(jsonPath("$.items[0].read").value(false));
  }

  @Test
  void markingReadAnswers204() throws Exception {
    mvc.perform(as("alice", post("/api/notifications/" + ID + "/read")))
        .andExpect(status().isNoContent());
    verify(queries).markRead(any(), eq(ID));
  }

  @Test
  void someoneElsesNotificationAnswers404() throws Exception {
    doThrow(new NotFound("Notification " + ID)).when(queries).markRead(any(), eq(ID));

    mvc.perform(as("alice", post("/api/notifications/" + ID + "/read")))
        .andExpect(status().isNotFound());
  }

  @Test
  void withoutATokenTheAnswerIs401() throws Exception {
    mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
  }
}
