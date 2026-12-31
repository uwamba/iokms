package rw.ulk.iokms.assistant.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import rw.ulk.iokms.TestTokens;
import rw.ulk.iokms.assistant.application.AnswerEnd;
import rw.ulk.iokms.assistant.application.AnswerListener;
import rw.ulk.iokms.assistant.application.Assistant;
import rw.ulk.iokms.assistant.application.PreparedAnswer;
import rw.ulk.iokms.assistant.application.Source;
import rw.ulk.iokms.assistant.domain.PromptPassage;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.ModelUnavailable;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.trust.domain.TrustBadge;
import rw.ulk.iokms.trust.domain.TrustScore;

// MockMvc's printer would read the headers while the stream thread still writes them
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@WebMvcTest(AskController.class)
@Import({SecurityConfig.class, AskStreams.class})
class AskControllerTest {

  private static final UUID CHUNK = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000011");
  private static final UUID ITEM = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000012");
  private static final String QUESTION = "{\"question\":\"How do we fail over mail?\"}";

  private static final Source SOURCE =
      new Source(
          CHUNK,
          ITEM,
          "Mail server failover",
          2,
          "Switch the MX record.",
          0.8,
          new TrustScore(0.9, TrustBadge.HIGH, List.of()));
  private static final PreparedAnswer PREPARED =
      new PreparedAnswer(
          "How do we fail over mail?",
          List.of(SOURCE),
          List.of(
              new PromptPassage(
                  1, "Mail server failover", 2, TrustBadge.HIGH, "Switch the MX record.")));

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private Assistant assistant;
  @MockitoBean private AuditRecorder audit;

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "alice", "reader");
  }

  private static MockHttpServletRequestBuilder ask(String body) {
    return as(
        "alice",
        post("/api/ask")
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.TEXT_EVENT_STREAM)
            .header("X-Request-Id", "req-42")
            .content(body));
  }

  /** Runs the request until the stream is complete, and returns what the browser received. */
  private String streamed(MockHttpServletRequestBuilder request) throws Exception {
    MvcResult result = mvc.perform(request).andExpect(request().asyncStarted()).andReturn();
    result.getAsyncResult(5_000);
    assertThat(result.getResponse().getContentType()).startsWith("text/event-stream");
    return result.getResponse().getContentAsString();
  }

  @Test
  void theAnswerStreamsSourcesThenWordsThenDone() throws Exception {
    when(assistant.prepare(
            argThat(user -> user.username().equals("alice")), eq("How do we fail over mail?")))
        .thenReturn(PREPARED);
    doAnswer(
            call -> {
              AnswerListener listener = call.getArgument(1);
              listener.sources(List.of(SOURCE));
              listener.token("Switch the MX ");
              listener.token("record [1].");
              listener.end(new AnswerEnd(List.of(CHUNK), 1, List.of()));
              return null;
            })
        .when(assistant)
        .answer(eq(PREPARED), any());

    String body = streamed(ask(QUESTION));

    assertThat(body)
        .containsSubsequence(
            "event:sources\ndata:{\"passages\":[{\"id\":\"" + CHUNK + "\",\"itemId\":\"" + ITEM,
            "\"itemTitle\":\"Mail server failover\"",
            "\"versionNumber\":2",
            "\"excerpt\":\"Switch the MX record.\"",
            "\"score\":0.8",
            "\"trust\":{\"value\":0.9,\"badge\":\"HIGH\"",
            "event:token\ndata:{\"text\":\"Switch the MX \"}",
            "event:token\ndata:{\"text\":\"record [1].\"}",
            "event:done\ndata:{",
            "\"citations\":[\"" + CHUNK + "\"]");
    assertThat(body).contains("\"removedCitations\":1").contains("\"warnings\":[]");
  }

  @Test
  void aBadQuestionAnswers422AsJsonBeforeAnyStreamStarts() throws Exception {
    when(assistant.prepare(any(), any()))
        .thenThrow(
            new InvalidFieldValues(List.of(new FieldError("question", "must not be blank"))));

    mvc.perform(ask("{\"question\":\"  \"}"))
        .andExpect(request().asyncNotStarted())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.details[0].field").value("question"))
        .andExpect(jsonPath("$.details[0].reason").value("must not be blank"))
        .andExpect(jsonPath("$.requestId").value("req-42"));
    verify(assistant, never()).answer(any(), any());
  }

  @Test
  void aModelThatIsDownBeforeTheStreamAnswers503AsJson() throws Exception {
    when(assistant.prepare(any(), any()))
        .thenThrow(new ModelUnavailable(new IllegalStateException("connection refused")));

    mvc.perform(ask(QUESTION))
        .andExpect(request().asyncNotStarted())
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.code").value("MODEL_UNAVAILABLE"))
        .andExpect(jsonPath("$.message").value(ModelUnavailable.MESSAGE))
        .andExpect(jsonPath("$.requestId").value("req-42"));
  }

  @Test
  void aModelFailureDuringTheStreamEndsItWithAnErrorEvent() throws Exception {
    when(assistant.prepare(any(), any())).thenReturn(PREPARED);
    doAnswer(
            call -> {
              AnswerListener listener = call.getArgument(1);
              listener.sources(List.of(SOURCE));
              listener.token("Switch ");
              throw new ModelUnavailable(new IllegalStateException("model crashed"));
            })
        .when(assistant)
        .answer(any(), any());

    String body = streamed(ask(QUESTION));

    assertThat(body)
        .containsSubsequence(
            "event:sources",
            "event:token",
            "event:error\ndata:{\"code\":\"MODEL_UNAVAILABLE\",\"message\":\""
                + ModelUnavailable.MESSAGE
                + "\",\"requestId\":\"req-42\"")
        .doesNotContain("event:done")
        .doesNotContain("model crashed");
    verify(audit)
        .record(
            argThat(id -> id.value().equals("kc-alice")),
            eq("ANSWER_FAILED"),
            eq("question: How do we fail over mail?"));
  }

  @Test
  void anUnexpectedBugEndsTheStreamWithoutShowingItsMessage() throws Exception {
    when(assistant.prepare(any(), any())).thenReturn(PREPARED);
    doThrow(new IllegalStateException("secret internals")).when(assistant).answer(any(), any());

    String body = streamed(ask(QUESTION));

    assertThat(body)
        .contains("event:error\ndata:{\"code\":\"INTERNAL\"")
        .contains("\"requestId\":\"req-42\"")
        .doesNotContain("secret internals");
  }

  @Test
  void withoutATokenTheAnswerIs401() throws Exception {
    mvc.perform(
            post("/api/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .content(QUESTION))
        .andExpect(status().isUnauthorized());
    verify(assistant, never()).prepare(any(), any());
  }

  @Test
  void aBodyThatIsNotJsonIsRefused() throws Exception {
    mvc.perform(
            as(
                "alice",
                post("/api/ask").contentType(MediaType.TEXT_PLAIN).content("How do we fail over?")))
        .andExpect(status().isUnsupportedMediaType());
    verify(assistant, never()).prepare(any(), any());
  }
}
