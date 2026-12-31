package rw.ulk.iokms.access.application;

import java.util.List;
import rw.ulk.iokms.access.domain.Classification;

/**
 * The answer of {@code GET /api/me}, in the shape agreed in {@code docs/api-contract.md}.
 *
 * @param id the token subject, the same value as an item's {@code ownerId}
 * @param department the department's name, or empty text when none is assigned
 * @param roles sorted, so the answer is stable
 */
public record Me(
    String id,
    String username,
    String displayName,
    String department,
    List<String> roles,
    Classification clearance) {

  public Me {
    roles = List.copyOf(roles);
  }
}
