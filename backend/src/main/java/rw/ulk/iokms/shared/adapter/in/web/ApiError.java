package rw.ulk.iokms.shared.adapter.in.web;

import java.util.List;
import rw.ulk.iokms.shared.domain.DomainException.Detail;

/**
 * The one error body of the API (spec D6 §3, {@code docs/api-contract.md}), so the web app needs
 * one piece of error code.
 *
 * @param code stable upper-case name, for example {@code FIELD_INVALID}
 * @param message plain words for the user; never a stack trace
 * @param requestId the id from {@link RequestIdFilter}, to quote in a report
 * @param details the problem with each field; empty when the error is not about input
 */
public record ApiError(String code, String message, String requestId, List<Detail> details) {

  public ApiError {
    details = details == null ? List.of() : List.copyOf(details);
  }
}
