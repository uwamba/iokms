package rw.ulk.iokms.access.application;

import rw.ulk.iokms.shared.domain.UserId;

/** Port to the stored user records (the {@code app_user} table). */
// A port, not a lambda type: adapters implement it as classes, and it may gain methods
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface UserDirectory {

  /**
   * Returns the user's profile, first recording the user with {@link UserProfile#newcomer()} values
   * if this is their first sign-in. Safe to call concurrently for the same user.
   */
  UserProfile profileOf(UserId id, String displayName);
}
