package rw.ulk.iokms.audit.application;

import java.util.List;

/**
 * One page of the audit log, newest first.
 *
 * @param total how many entries match, over all pages
 */
public record AuditPage(List<AuditEventView> events, long total) {

  public AuditPage {
    events = List.copyOf(events);
  }
}
