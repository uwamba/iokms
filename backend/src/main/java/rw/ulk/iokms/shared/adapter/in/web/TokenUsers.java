package rw.ulk.iokms.shared.adapter.in.web;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * Builds a {@link SignedInUser} from a verified access token: subject, {@code preferred_username},
 * {@code name}, the roles found by {@link KeycloakRoles}, and the {@code groups} claim. Keycloak
 * writes groups as paths ({@code /auditors}); the leading slash is dropped.
 */
final class TokenUsers {

  private TokenUsers() {}

  static SignedInUser from(JwtAuthenticationToken authentication) {
    Jwt token = authentication.getToken();
    return new SignedInUser(
        new UserId(token.getSubject()),
        token.getClaimAsString("preferred_username"),
        token.getClaimAsString("name"),
        roles(authentication.getAuthorities()),
        groups(token));
  }

  private static Set<String> roles(Collection<GrantedAuthority> authorities) {
    return authorities.stream()
        .map(GrantedAuthority::getAuthority)
        .filter(name -> name.startsWith(KeycloakRoles.PREFIX))
        .map(name -> name.substring(KeycloakRoles.PREFIX.length()))
        .collect(Collectors.toSet());
  }

  private static Set<String> groups(Jwt token) {
    if (!(token.getClaims().get("groups") instanceof Collection<?> groups)) {
      return Set.of();
    }
    return groups.stream()
        .filter(String.class::isInstance)
        .map(String.class::cast)
        .map(group -> group.startsWith("/") ? group.substring(1) : group)
        .filter(group -> !group.isBlank())
        .collect(Collectors.toSet());
  }
}
