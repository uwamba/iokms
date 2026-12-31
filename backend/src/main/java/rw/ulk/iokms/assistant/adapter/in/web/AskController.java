package rw.ulk.iokms.assistant.adapter.in.web;

import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.assistant.application.Assistant;
import rw.ulk.iokms.assistant.application.PreparedAnswer;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.retrieval.application.AuditedRetriever;
import rw.ulk.iokms.shared.domain.DomainException;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * {@code POST /api/ask} (spec D6 §2). The passages are found before the stream starts, so a bad
 * question or a model that is down answers as a normal JSON error. Once streaming, a failure is
 * sent as an {@code error} event.
 */
@RestController
class AskController {

  private static final Logger LOG = LoggerFactory.getLogger(AskController.class);
  static final Duration STREAM_TIMEOUT = Duration.ofMinutes(5);
  static final String REQUEST_ID = "X-Request-Id";

  /** The audit action counted as a failed answer in the analytics. */
  static final String ANSWER_FAILED = "ANSWER_FAILED";

  private final Assistant assistant;
  private final TaskExecutor streams;
  private final AuditRecorder audit;

  AskController(
      Assistant assistant, @Qualifier(AskStreams.NAME) TaskExecutor streams, AuditRecorder audit) {
    this.assistant = assistant;
    this.streams = streams;
    this.audit = audit;
  }

  @PostMapping(path = "/api/ask", consumes = MediaType.APPLICATION_JSON_VALUE)
  SseEmitter ask(SignedInUser user, @RequestBody AskRequest body, HttpServletResponse response) {
    PreparedAnswer prepared = assistant.prepare(user, body.question());
    String requestId = response.getHeader(REQUEST_ID);
    SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT.toMillis());
    streams.execute(() -> stream(user.id(), prepared, emitter, requestId == null ? "" : requestId));
    return emitter;
  }

  // The stream must always end with an event or a clean close, whatever failed
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  void stream(UserId asker, PreparedAnswer prepared, SseEmitter emitter, String requestId) {
    SseAnswer answer = new SseAnswer(emitter);
    try {
      assistant.answer(prepared, answer);
    } catch (SseAnswer.ClientGone gone) {
      LOG.debug("The client left before the answer was complete", gone);
    } catch (DomainException failure) {
      if (LOG.isWarnEnabled()) {
        LOG.warn("Answer {} failed: {}", requestId, failure.getMessage(), failure);
      }
      recordFailure(asker, prepared);
      sendQuietly(answer, new StreamError(failure.code(), failure.getMessage(), requestId));
    } catch (RuntimeException bug) {
      LOG.error("Answer {} failed unexpectedly", requestId, bug);
      recordFailure(asker, prepared);
      sendQuietly(
          answer,
          new StreamError(
              "INTERNAL",
              "Something went wrong. Please quote the request id when you report it.",
              requestId));
    }
    emitter.complete();
  }

  /** Counted in the analytics; a failure to record it must not leave the stream open. */
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void recordFailure(UserId asker, PreparedAnswer prepared) {
    String question = prepared.question();
    String cut =
        question.length() > AuditedRetriever.MAX_QUESTION
            ? question.substring(0, AuditedRetriever.MAX_QUESTION)
            : question;
    try {
      audit.record(asker, ANSWER_FAILED, "question: " + cut);
    } catch (RuntimeException e) {
      LOG.error("Could not record the failed answer", e);
    }
  }

  private static void sendQuietly(SseAnswer answer, StreamError error) {
    try {
      answer.error(error);
    } catch (SseAnswer.ClientGone gone) {
      LOG.debug("The client left before the error could be sent", gone);
    }
  }
}
