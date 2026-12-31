package rw.ulk.iokms.knowledge.application;

import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.jobs.application.Outbox;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;

/**
 * Stores an item's access policy. When it changes, the copy of the rules on the item's chunks must
 * follow (spec D5 §1), published or not yet (a file's chunks exist before approval), so a job for
 * that is stored in the same transaction.
 */
@Component
public class PolicyUpdates {

  private final ItemPolicies policies;
  private final Outbox outbox;

  public PolicyUpdates(ItemPolicies policies, Outbox outbox) {
    this.policies = policies;
    this.outbox = outbox;
  }

  /** Stores the item's policy, and queues the chunk update if an existing policy changed. */
  public void save(KnowledgeItem item, AccessPolicy policy) {
    Optional<AccessPolicy> before = policies.find(item.id());
    policies.save(item.id(), policy);
    if (before.isPresent() && !before.get().equals(policy)) {
      outbox.add(Job.of(JobType.ITEM_ACCESS_CHANGED, item.id().value(), Map.of()));
    }
  }
}
