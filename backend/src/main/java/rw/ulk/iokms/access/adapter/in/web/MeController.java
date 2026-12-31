package rw.ulk.iokms.access.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.application.Me;
import rw.ulk.iokms.access.application.SignedInUser;

/** {@code GET /api/me}: who is signed in, for the web app's header and button rules. */
@RestController
@RequestMapping("/api/me")
class MeController {

  private final CurrentUserService users;

  MeController(CurrentUserService users) {
    this.users = users;
  }

  @GetMapping
  Me me(SignedInUser user) {
    return users.me(user);
  }
}
