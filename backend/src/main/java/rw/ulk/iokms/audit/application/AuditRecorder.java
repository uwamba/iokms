package rw.ulk.iokms.audit.application;

import java.time.Clock;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.audit.domain.AuditChain;
import rw.ulk.iokms.audit.domain.AuditEntry;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.shared.domain.UserId;

/**
 * Writes one entry to the hash-chained audit log (spec D5 §5).
 *
 * <p>It joins the caller's transaction, so an action and its audit entry are stored together or not
 * at all. The request id comes from the log context set by the web layer, which links the entry to
 * the user's error report and the application log (spec D6 §3).
 */
@Service
public class AuditRecorder {

  /** Key under which the web layer puts the request id into the log context. */
  static final String REQUEST_ID = "requestId";

  private final AuditLog log;
  private final Clock clock;
  private final AuditChain chain = new AuditChain();

  public AuditRecorder(AuditLog log, Clock clock) {
    this.log = log;
    this.clock = clock;
  }

  /**
   * @param action what happened, for example {@code ITEM_APPROVED}
   * @param subject what it happened to, for example {@code item:<id>}
   */
  @Transactional
  public void record(UserId actor, String action, String subject) {
    log.lockForAppend();
    AuditEntry entry = new AuditEntry(actor, action, subject, currentRequestId());
    log.append(chain.next(log.last(), entry, clock.instant()));
  }

  private static String currentRequestId() {
    String requestId = MDC.get(REQUEST_ID);
    return requestId == null ? "" : requestId;
  }
}
