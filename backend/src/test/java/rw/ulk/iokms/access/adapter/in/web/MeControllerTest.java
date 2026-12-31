package rw.ulk.iokms.access.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.application.UserDirectory;
import rw.ulk.iokms.access.application.UserProfile;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/** {@code GET /api/me} answers exactly the shape agreed in {@code docs/api-contract.md}. */
@WebMvcTest(MeController.class)
@Import({SecurityConfig.class, CurrentUserService.class})
class MeControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private UserDirectory directory;

  @Test
  void answersTheAgreedShape() throws Exception {
    when(decoder.decode("t"))
        .thenReturn(
            Jwt.withTokenValue("t")
                .header("alg", "RS256")
                .subject("kc-bob")
                .claim("preferred_username", "bob")
                .claim("name", "Bob Mugisha")
                .claim("realm_access", Map.of("roles", List.of("reviewer", "reader")))
                .build());
    when(directory.profileOf(eq(new UserId("kc-bob")), any()))
        .thenReturn(
            new UserProfile(
                Optional.of(new DepartmentId(UUID.randomUUID())),
                "Human Resources",
                Classification.CONFIDENTIAL));

    mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer t"))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {"id": "kc-bob", "username": "bob", "displayName": "Bob Mugisha",
                     "department": "Human Resources", "roles": ["reader", "reviewer"],
                     "clearance": "CONFIDENTIAL"}
                    """,
                    true));
  }

  @Test
  void needsAToken() throws Exception {
    mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
  }
}
