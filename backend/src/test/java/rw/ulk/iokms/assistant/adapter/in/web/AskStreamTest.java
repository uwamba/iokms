package rw.ulk.iokms.assistant.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import rw.ulk.iokms.assistant.application.AnswerListener;
import rw.ulk.iokms.assistant.application.Assistant;
import rw.ulk.iokms.assistant.application.PreparedAnswer;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.shared.domain.ModelUnavailable;
import rw.ulk.iokms.shared.domain.UserId;

/** What the stream does when the browser goes away, which a MockMvc test cannot reproduce. */
class AskStreamTest {

  private static final PreparedAnswer NOTHING = new PreparedAnswer("How?", List.of(), List.of());
  private static final UserId ALICE = new UserId("kc-alice");

  /** A browser that closed the connection: every send fails, and closing is recorded. */
  private static final class ClosedBrowser extends SseEmitter {
    int sendsTried;
    boolean completed;

    @Override
    public void send(SseEventBuilder event) throws IOException {
      sendsTried++;
      throw new IOException("Broken pipe");
    }

    @Override
    public synchronized void complete() {
      completed = true;
    }
  }

  private final Assistant assistant = mock(Assistant.class);
  private final AuditRecorder audit = mock(AuditRecorder.class);
  private final AskController controller =
      new AskController(assistant, new SyncTaskExecutor(), audit);
  private final List<String> reached = new ArrayList<>();

  @Test
  void aBrowserThatLeftStopsTheAnswerQuietlyAndTheStreamIsClosed() {
    doAnswer(
            call -> {
              AnswerListener listener = call.getArgument(1);
              listener.sources(List.of());
              reached.add("after the failed send");
              return null;
            })
        .when(assistant)
        .answer(any(), any());
    ClosedBrowser browser = new ClosedBrowser();

    assertThatNoException().isThrownBy(() -> controller.stream(ALICE, NOTHING, browser, "req-1"));

    assertThat(reached)
        .as("a failed send stops the answer, so the model is not kept busy")
        .isEmpty();
    assertThat(browser.sendsTried).isEqualTo(1);
    assertThat(browser.completed).isTrue();
    verifyNoInteractions(audit);
  }

  @Test
  void anErrorThatCannotBeSentEitherStillClosesTheStream() {
    doAnswer(
            call -> {
              throw new ModelUnavailable(new IllegalStateException("model crashed"));
            })
        .when(assistant)
        .answer(any(), any());
    ClosedBrowser browser = new ClosedBrowser();

    assertThatNoException().isThrownBy(() -> controller.stream(ALICE, NOTHING, browser, "req-1"));

    assertThat(browser.sendsTried).as("the error event was tried once").isEqualTo(1);
    assertThat(browser.completed).isTrue();
    verify(audit).record(ALICE, AskController.ANSWER_FAILED, "question: How?");
  }

  @Test
  void aFailureThatCannotBeRecordedStillEndsTheStreamAndALongQuestionIsCut() {
    String longQuestion = "q".repeat(250);
    PreparedAnswer prepared = new PreparedAnswer(longQuestion, List.of(), List.of());
    doAnswer(
            call -> {
              throw new IllegalStateException("bug");
            })
        .when(assistant)
        .answer(any(), any());
    doThrow(new IllegalStateException("audit down")).when(audit).record(any(), any(), any());
    ClosedBrowser browser = new ClosedBrowser();

    assertThatNoException().isThrownBy(() -> controller.stream(ALICE, prepared, browser, "r"));

    verify(audit).record(ALICE, AskController.ANSWER_FAILED, "question: " + "q".repeat(200));
    assertThat(browser.completed).isTrue();
  }

  @Test
  void aStreamThatTimedOutCountsAsABrowserThatLeft() {
    SseEmitter timedOut = new SseEmitter(1L);
    timedOut.complete();
    SseAnswer answer = new SseAnswer(timedOut);

    assertThatThrownBy(() -> answer.token("late"))
        .isInstanceOf(SseAnswer.ClientGone.class)
        .hasMessage("the client closed the stream")
        .hasCauseInstanceOf(IllegalStateException.class);
  }
}
