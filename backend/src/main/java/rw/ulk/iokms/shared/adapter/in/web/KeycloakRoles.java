package rw.ulk.iokms.shared.adapter.in.web;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Reads Keycloak's realm roles ({@code realm_access.roles}) from an access token and turns each
 * into a Spring role: {@code author} becomes {@code ROLE_author}. A missing or malformed claim
 * gives no roles, never an error.
 */
public final class KeycloakRoles implements Converter<Jwt, Collection<GrantedAuthority>> {

  static final String PREFIX = "ROLE_";

  @Override
  public Collection<GrantedAuthority> convert(Jwt token) {
    return roleNames(token).stream()
        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(PREFIX + role))
        .toList();
  }

  static List<String> roleNames(Jwt token) {
    if (!(token.getClaims().get("realm_access") instanceof Map<?, ?> realmAccess)
        || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
      return List.of();
    }
    return roles.stream().filter(String.class::isInstance).map(String.class::cast).toList();
  }
}
