package rw.ulk.iokms.shared.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

  @Test
  void aSafeIncomingIdIsKept() {
    assertThat(RequestIdFilter.chooseId("req-42-ABC")).isEqualTo("req-42-ABC");
    assertThat(RequestIdFilter.chooseId("a".repeat(64))).isEqualTo("a".repeat(64));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"has space", "line\nbreak", "<script>", "x;y"})
  void aMissingOrUnsafeIdIsReplacedByANewUuid(String incoming) {
    String chosen = RequestIdFilter.chooseId(incoming);

    assertThat(UUID.fromString(chosen)).isNotNull();
  }

  @Test
  void anOverlongIdIsReplaced() {
    assertThat(RequestIdFilter.chooseId("a".repeat(65))).hasSize(36);
  }

  @Test
  void theIdIsInTheLogContextDuringTheRequestAndRemovedAfter() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(RequestIdFilter.HEADER, "req-1");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> seenInLog = new AtomicReference<>();
    AtomicReference<String> seenOnRequest = new AtomicReference<>();

    new RequestIdFilter()
        .doFilter(
            request,
            response,
            (req, res) -> {
              seenInLog.set(MDC.get(RequestIdFilter.LOG_KEY));
              seenOnRequest.set(RequestIdFilter.of(request));
            });

    assertThat(seenInLog.get()).isEqualTo("req-1");
    assertThat(seenOnRequest.get()).isEqualTo("req-1");
    assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("req-1");
    assertThat(MDC.get(RequestIdFilter.LOG_KEY)).isNull();
  }

  @Test
  void outsideARequestThereIsNoId() {
    assertThat(RequestIdFilter.of(new MockHttpServletRequest())).isEmpty();
  }
}
