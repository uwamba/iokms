package rw.ulk.iokms.audit.application;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.AdminOnly;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.audit.domain.ChainCheck;
import rw.ulk.iokms.audit.domain.ChainVerifier;

/** What administrators see of the audit log (spec D5 §5): its entries, and whether it is intact. */
@Service
@Transactional(readOnly = true)
public class AuditQueries {

  /** The largest page, so one request cannot pull the whole log. */
  static final int MAX_PAGE_SIZE = 200;

  private final AuditReads reads;
  private final AuditLog log;
  private final ChainVerifier verifier = new ChainVerifier();

  public AuditQueries(AuditReads reads, AuditLog log) {
    this.reads = reads;
    this.log = log;
  }

  /**
   * A page of entries, newest first; a page below 0 is the first page, and the size is kept between
   * 1 and {@value #MAX_PAGE_SIZE}.
   *
   * @param action only this action when not blank
   * @throws rw.ulk.iokms.shared.domain.Forbidden without the admin role
   */
  public AuditPage entries(SignedInUser admin, String action, int page, int size) {
    AdminOnly.require(admin);
    Optional<String> only =
        action == null || action.isBlank() ? Optional.empty() : Optional.of(action.strip());
    return reads.newestFirst(only, Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE));
  }

  /**
   * Recomputes every hash in order and reports the first break (spec D5 §5).
   *
   * @throws rw.ulk.iokms.shared.domain.Forbidden without the admin role
   */
  public ChainCheck check(SignedInUser admin) {
    AdminOnly.require(admin);
    return verifier.verify(log.allInOrder());
  }
}
