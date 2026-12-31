package rw.ulk.iokms.knowledge.application;

import java.util.Objects;
import java.util.Optional;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;

/**
 * Everything the item page shows ({@code ItemDetail} in {@code docs/api-contract.md}).
 *
 * @param revision send it back with a change; a different stored revision means someone else
 *     changed the item first
 * @param published the live version; empty if never approved
 * @param draft the version being worked on, shown to the owner only; empty otherwise
 */
public record ItemDetail(
    ItemSummary summary,
    long revision,
    AccessPolicy policy,
    Optional<KnowledgeVersion> published,
    Optional<KnowledgeVersion> draft) {

  public ItemDetail {
    Objects.requireNonNull(summary, "summary");
    Objects.requireNonNull(policy, "policy");
    Objects.requireNonNull(published, "published");
    Objects.requireNonNull(draft, "draft");
  }
}
