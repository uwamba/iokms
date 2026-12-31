package rw.ulk.iokms.access.application;

/** The realm roles the backend checks; Keycloak's dev realm defines the same names. */
public final class Roles {

  public static final String AUTHOR = "author";
  public static final String REVIEWER = "reviewer";
  public static final String ADMIN = "admin";

  private Roles() {}
}
