package rw.ulk.iokms.audit.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.application.AuditPage;
import rw.ulk.iokms.audit.application.AuditQueries;
import rw.ulk.iokms.audit.domain.BreakReason;
import rw.ulk.iokms.audit.domain.ChainCheck;

/** The audit log screen ({@code docs/api-contract.md}, D5 §5). */
@RestController
class AuditController {

  private final AuditQueries queries;

  AuditController(AuditQueries queries) {
    this.queries = queries;
  }

  @GetMapping("/api/audit")
  AuditPage entries(
      SignedInUser user,
      @RequestParam(required = false) String action,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int size) {
    return queries.entries(user, action, page, size);
  }

  @GetMapping("/api/audit/check")
  CheckResponse check(SignedInUser user) {
    return CheckResponse.from(queries.check(user));
  }

  /** {@code firstBreakAt} is 0 and {@code reason} null when the chain is intact. */
  record CheckResponse(int eventsChecked, boolean intact, long firstBreakAt, BreakReason reason) {

    static CheckResponse from(ChainCheck check) {
      return new CheckResponse(
          check.eventsChecked(), check.isIntact(), check.firstBreakAt(), check.reason());
    }
  }
}
