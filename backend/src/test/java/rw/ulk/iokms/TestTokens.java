package rw.ulk.iokms;

import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Keycloak-like access tokens for web tests, decoded by a mock {@link JwtDecoder}. */
public final class TestTokens {

  private TestTokens() {}

  /**
   * Teaches the decoder a token for user {@code kc-<name>} with the given realm roles; the token
   * value is the name itself.
   */
  public static void register(JwtDecoder decoder, String name, String... roles) {
    Jwt token =
        Jwt.withTokenValue(name)
            .header("alg", "RS256")
            .subject("kc-" + name)
            .claim("preferred_username", name)
            .claim("name", name)
            .claim("realm_access", Map.of("roles", List.of(roles)))
            .build();
    when(decoder.decode(name)).thenReturn(token);
  }

  /** Sends the request as the named user. */
  public static MockHttpServletRequestBuilder as(
      String name, MockHttpServletRequestBuilder request) {
    return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + name);
  }
}
