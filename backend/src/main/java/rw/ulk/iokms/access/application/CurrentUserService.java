package rw.ulk.iokms.access.application;

import java.util.Objects;
import org.springframework.stereotype.Service;
import rw.ulk.iokms.access.domain.Viewer;

/**
 * Combines what the token says about a user with what the organization records about them.
 *
 * <p>Step 1 "Identify" of spec D2 §4: {@link #viewer} is what every access check starts from.
 */
@Service
public final class CurrentUserService {

  private final UserDirectory directory;

  public CurrentUserService(UserDirectory directory) {
    this.directory = Objects.requireNonNull(directory, "directory");
  }

  public Me me(SignedInUser user) {
    UserProfile profile = directory.profileOf(user.id(), user.displayName());
    return new Me(
        user.id().value(),
        user.username(),
        user.displayName(),
        profile.departmentName(),
        user.roles().stream().sorted().toList(),
        profile.clearance());
  }

  public Viewer viewer(SignedInUser user) {
    UserProfile profile = directory.profileOf(user.id(), user.displayName());
    return new Viewer(user.id(), profile.department(), user.groups(), profile.clearance());
  }
}
