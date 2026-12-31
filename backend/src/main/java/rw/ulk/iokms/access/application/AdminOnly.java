package rw.ulk.iokms.access.application;

import rw.ulk.iokms.shared.domain.Forbidden;

/** The one check every administration use case starts with (D6 §1: admin endpoints). */
public final class AdminOnly {

  private AdminOnly() {}

  /**
   * @throws Forbidden without the {@code admin} role
   */
  public static void require(SignedInUser user) {
    if (!user.hasRole(Roles.ADMIN)) {
      throw new Forbidden("Only administrators can do this");
    }
  }
}
