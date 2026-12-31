package rw.ulk.iokms.trust.application;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import rw.ulk.iokms.knowledge.domain.ItemStatus;

/**
 * What the database knows about an item that the five trust factors need.
 *
 * @param confirmedAt when the live version was approved; empty if it never was
 * @param ownerIsApprover the owner has approved at least one review (roles live in Keycloak)
 * @param ownerInItemDepartment the owner belongs to the department of the item's type
 * @param requiredFieldsFilled required fields with a value in the live version
 */
public record TrustFacts(
    ItemStatus status,
    int reviewCycleDays,
    Optional<Instant> confirmedAt,
    boolean ownerIsApprover,
    boolean ownerInItemDepartment,
    int requiredFieldsFilled,
    int requiredFieldsTotal) {

  public TrustFacts {
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(confirmedAt, "confirmedAt");
  }
}
