package rw.ulk.iokms.assistant.adapter.in.web;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import rw.ulk.iokms.assistant.application.AnswerEnd;
import rw.ulk.iokms.assistant.application.AnswerListener;
import rw.ulk.iokms.assistant.application.Source;

/**
 * Sends the answer as server-sent events in the contract's shape: {@code sources}, {@code token}
 * repeated, {@code done}. If the browser has gone away, sending fails and the answer stops, so the
 * model does not keep working for nobody.
 */
final class SseAnswer implements AnswerListener {

  private final SseEmitter emitter;

  SseAnswer(SseEmitter emitter) {
    this.emitter = emitter;
  }

  @Override
  public void sources(List<Source> sources) {
    send("sources", Map.of("passages", sources));
  }

  @Override
  public void token(String text) {
    send("token", Map.of("text", text));
  }

  @Override
  public void end(AnswerEnd end) {
    send(
        "done",
        Map.of(
            "citations", end.citations(),
            "removedCitations", end.removedCitations(),
            "warnings", end.warnings()));
  }

  void error(StreamError error) {
    send("error", error);
  }

  private void send(String event, Object data) {
    try {
      emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
    } catch (IOException | IllegalStateException e) {
      throw new ClientGone(e);
    }
  }

  /** The browser closed the connection. */
  static final class ClientGone extends RuntimeException {
    private static final long serialVersionUID = 1L;

    ClientGone(Throwable cause) {
      super("the client closed the stream", cause);
    }
  }
}
