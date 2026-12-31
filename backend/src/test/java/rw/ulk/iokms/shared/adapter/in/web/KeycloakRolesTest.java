package rw.ulk.iokms.shared.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakRolesTest {

  private static Jwt token(Map<String, Object> claims) {
    Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "RS256").subject("kc-1");
    claims.forEach(builder::claim);
    return builder.build();
  }

  private static List<String> authorities(Jwt token) {
    return new KeycloakRoles().convert(token).stream().map(GrantedAuthority::getAuthority).toList();
  }

  @Test
  void realmRolesBecomeSpringRoles() {
    Jwt token = token(Map.of("realm_access", Map.of("roles", List.of("reader", "author"))));

    assertThat(authorities(token)).containsExactly("ROLE_reader", "ROLE_author");
  }

  @Test
  void aTokenWithoutRealmAccessHasNoRoles() {
    assertThat(authorities(token(Map.of("scope", "openid")))).isEmpty();
  }

  @Test
  void malformedClaimsGiveNoRolesInsteadOfAnError() {
    assertThat(authorities(token(Map.of("realm_access", "not a map")))).isEmpty();
    assertThat(authorities(token(Map.of("realm_access", Map.of("roles", "admin"))))).isEmpty();
    assertThat(authorities(token(Map.of("realm_access", Map.of("other", List.of("x")))))).isEmpty();
  }

  @Test
  void entriesThatAreNotTextAreSkipped() {
    Jwt token =
        token(Map.of("realm_access", Map.of("roles", Arrays.asList("reviewer", 7, List.of()))));

    assertThat(authorities(token)).containsExactly("ROLE_reviewer");
  }
}
