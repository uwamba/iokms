package rw.ulk.iokms.access.application;

import java.util.Objects;
import java.util.Set;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * Who is calling, as the identity provider vouches for it: the token's subject, names, roles and
 * directory groups. Controllers receive it as a parameter and never read the token themselves.
 *
 * @param roles realm roles such as {@code author} or {@code reviewer}
 * @param groups directory groups, used by group-based access policies
 */
public record SignedInUser(
    UserId id, String username, String displayName, Set<String> roles, Set<String> groups) {

  public SignedInUser {
    Objects.requireNonNull(id, "id");
    username = username == null ? "" : username;
    displayName = displayName == null || displayName.isBlank() ? username : displayName;
    roles = roles == null ? Set.of() : Set.copyOf(roles);
    groups = groups == null ? Set.of() : Set.copyOf(groups);
  }

  public boolean hasRole(String role) {
    return roles.contains(role);
  }
}
