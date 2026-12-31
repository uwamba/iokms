package rw.ulk.iokms.shared.adapter.in.web;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.domain.IllegalTransition;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.LifecycleAction;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;

/**
 * The web layer as a client sees it: token check, request id, signed-in user, and the one error
 * body for every failure (spec D6 §3). Tokens are decoded by a mock, so no Keycloak is needed.
 */
@WebMvcTest(controllers = WebApiTest.Probe.class)
@Import({SecurityConfig.class, WebApiTest.Probe.class})
class WebApiTest {

  private static final String GOOD = "good-token";

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;

  /** A test-only controller that shows the user or fails on purpose. */
  @RestController
  static class Probe {

    record Body(@NotBlank(message = "must not be blank") String title) {}

    @GetMapping("/api/probe/me")
    SignedInUser me(SignedInUser user) {
      return user;
    }

    @GetMapping("/api/probe/invalid")
    void invalid() {
      throw new InvalidFieldValues(List.of(new FieldError("hours", "must be a number")));
    }

    @GetMapping("/api/probe/missing")
    void missing() {
      throw new NotFound("Item 42");
    }

    @GetMapping("/api/probe/forbidden")
    void forbidden() {
      throw new Forbidden("Only reviewers may approve");
    }

    @GetMapping("/api/probe/conflict")
    void conflict() {
      throw new IllegalTransition(ItemStatus.DRAFT, LifecycleAction.APPROVE);
    }

    @GetMapping("/api/probe/too-large")
    void tooLarge() {
      throw new MaxUploadSizeExceededException(50L * 1024 * 1024);
    }

    @GetMapping("/api/probe/bug")
    void bug() {
      throw new IllegalStateException("secret internal detail");
    }

    @PostMapping("/api/probe/body")
    Body body(@Valid @RequestBody Body body) {
      return body;
    }
  }

  @BeforeEach
  void tokens() {
    Jwt alice =
        Jwt.withTokenValue(GOOD)
            .header("alg", "RS256")
            .subject("kc-alice")
            .claim("preferred_username", "alice")
            .claim("name", "Alice Uwase")
            .claim("realm_access", Map.of("roles", List.of("reader", "author")))
            .claim("groups", List.of("/auditors", "/", "it-ops"))
            .build();
    when(decoder.decode(GOOD)).thenReturn(alice);
    when(decoder.decode("expired")).thenThrow(new BadJwtException("Jwt expired"));
  }

  private static MockHttpServletRequestBuilder signedIn(MockHttpServletRequestBuilder request) {
    return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + GOOD);
  }

  @Test
  void withoutATokenTheAnswerIs401InTheErrorFormat() throws Exception {
    mvc.perform(get("/api/probe/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        .andExpect(jsonPath("$.message").value("Sign in to continue"))
        .andExpect(jsonPath("$.requestId").value(not(emptyString())))
        .andExpect(jsonPath("$.details").isEmpty());
  }

  @Test
  void anInvalidTokenIsAlso401() throws Exception {
    mvc.perform(get("/api/probe/me").header(HttpHeaders.AUTHORIZATION, "Bearer expired"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void aValidTokenGivesTheControllerTheSignedInUser() throws Exception {
    mvc.perform(signedIn(get("/api/probe/me")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id.value").value("kc-alice"))
        .andExpect(jsonPath("$.username").value("alice"))
        .andExpect(jsonPath("$.displayName").value("Alice Uwase"))
        .andExpect(jsonPath("$.roles", containsInAnyOrder("reader", "author")))
        .andExpect(jsonPath("$.groups", containsInAnyOrder("auditors", "it-ops")));
  }

  @Test
  void theRequestIdIsKeptFromTheProxyAndRepeatedInTheErrorBody() throws Exception {
    mvc.perform(signedIn(get("/api/probe/missing")).header(RequestIdFilter.HEADER, "req-77"))
        .andExpect(header().string(RequestIdFilter.HEADER, "req-77"))
        .andExpect(jsonPath("$.requestId").value("req-77"));
  }

  @Test
  void invalidFieldValuesAre422WithEveryFieldProblem() throws Exception {
    mvc.perform(signedIn(get("/api/probe/invalid")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("FIELD_INVALID"))
        .andExpect(jsonPath("$.details[0].field").value("hours"))
        .andExpect(jsonPath("$.details[0].reason").value("must be a number"));
  }

  @Test
  void anInvalidRequestBodyIs422WithTheField() throws Exception {
    mvc.perform(
            signedIn(post("/api/probe/body"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \" \"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("FIELD_INVALID"))
        .andExpect(jsonPath("$.details[0].field").value("title"))
        .andExpect(jsonPath("$.details[0].reason").value("must not be blank"));
  }

  @Test
  void anUnreadableBodyIs422() throws Exception {
    mvc.perform(
            signedIn(post("/api/probe/body")).contentType(MediaType.APPLICATION_JSON).content("{"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("BODY_INVALID"));
  }

  @Test
  void notFoundIs404() throws Exception {
    mvc.perform(signedIn(get("/api/probe/missing")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("Item 42 was not found"));
  }

  @Test
  void forbiddenIs403() throws Exception {
    mvc.perform(signedIn(get("/api/probe/forbidden")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void aRefusedMoveIs409() throws Exception {
    mvc.perform(signedIn(get("/api/probe/conflict")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ILLEGAL_TRANSITION"));
  }

  @Test
  void anUnexpectedErrorIs500AndHidesItsDetails() throws Exception {
    mvc.perform(signedIn(get("/api/probe/bug")))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL"))
        .andExpect(
            jsonPath("$.message")
                .value("Something went wrong. Please quote the request id when you report it."));
  }

  @Test
  void anUnknownPathIs404AndAWrongMethodIs405() throws Exception {
    mvc.perform(signedIn(get("/api/nothing-here")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    mvc.perform(signedIn(delete("/api/probe/me")))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
  }

  @Test
  void anUploadOverTheLimitIs422OnTheFileField() throws Exception {
    mvc.perform(signedIn(get("/api/probe/too-large")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"))
        .andExpect(jsonPath("$.details[0].field").value("file"))
        .andExpect(jsonPath("$.details[0].reason").value("is larger than 50 MB"));
  }
}
