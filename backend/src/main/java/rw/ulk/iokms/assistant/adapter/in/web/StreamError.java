package rw.ulk.iokms.assistant.adapter.in.web;

import java.util.List;

/** The {@code error} event: the usual error body (spec D6 §3), sent inside the stream. */
record StreamError(String code, String message, String requestId, List<Object> details) {

  StreamError(String code, String message, String requestId) {
    this(code, message, requestId, List.of());
  }
}
