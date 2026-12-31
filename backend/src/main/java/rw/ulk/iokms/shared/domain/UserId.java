package rw.ulk.iokms.shared.domain;

/**
 * Identifier of a user: the subject id Keycloak gives at sign-in (spec D1). Shared by all modules.
 */
public record UserId(String value) {

  public UserId {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("user id must not be blank");
    }
  }
}
