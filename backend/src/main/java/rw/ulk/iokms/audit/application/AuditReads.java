package rw.ulk.iokms.audit.application;

import java.util.Optional;

/** Reads the audit log for people; the hash chain itself is read through the domain's log. */
// A port that adapters implement, not a lambda target
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface AuditReads {

  /**
   * @param action only entries with this action, if given
   * @param page from 0
   */
  AuditPage newestFirst(Optional<String> action, int page, int size);
}
