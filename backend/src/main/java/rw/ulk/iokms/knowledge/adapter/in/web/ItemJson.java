package rw.ulk.iokms.knowledge.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemDetail;
import rw.ulk.iokms.knowledge.application.ItemInput;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;

/** The JSON bodies of {@code /api/items}, exactly as in {@code docs/api-contract.md}. */
interface ItemJson {

  /** A JSON {@code null} value becomes empty text, which reads as unset. */
  private static Map<String, String> withoutNullValues(Map<String, String> values) {
    if (values == null) {
      return Map.of();
    }
    return values.entrySet().stream()
        .collect(
            Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> entry.getValue() == null ? "" : entry.getValue()));
  }

  /** Body of {@code POST /api/items}. */
  record CreateRequest(
      @NotNull(message = "is required") UUID typeId,
      String title,
      String content,
      Map<String, String> fieldValues,
      @Valid PolicyRequest policy) {

    public CreateRequest {
      fieldValues = Map.copyOf(withoutNullValues(fieldValues));
    }

    ItemInput input() {
      return new ItemInput(title, content, fieldValues, PolicyRequest.input(policy));
    }
  }

  /** Body of {@code PUT /api/items/{id}}. */
  record UpdateRequest(
      String title,
      String content,
      Map<String, String> fieldValues,
      @Valid PolicyRequest policy,
      @NotNull(message = "is required") Long revision) {

    public UpdateRequest {
      fieldValues = Map.copyOf(withoutNullValues(fieldValues));
    }

    ItemInput input() {
      return new ItemInput(title, content, fieldValues, PolicyRequest.input(policy));
    }
  }

  record PolicyRequest(
      Visibility visibility, Classification classification, Set<String> allowedGroups) {

    public PolicyRequest {
      allowedGroups =
          allowedGroups == null
              ? Set.of()
              : Set.copyOf(allowedGroups.stream().filter(Objects::nonNull).toList());
    }

    static ItemInput.PolicyInput input(PolicyRequest policy) {
      return policy == null
          ? null
          : new ItemInput.PolicyInput(
              policy.visibility(), policy.classification(), policy.allowedGroups());
    }
  }

  /** Answer of the item calls. */
  record DetailResponse(
      String id,
      String title,
      String typeId,
      String typeName,
      ItemStatus status,
      String ownerId,
      String ownerName,
      Instant updatedAt,
      long revision,
      PolicyResponse policy,
      VersionResponse published,
      VersionResponse draft) {

    static DetailResponse from(ItemDetail detail) {
      ItemSummary summary = detail.summary();
      return new DetailResponse(
          summary.id(),
          summary.title(),
          summary.typeId(),
          summary.typeName(),
          summary.status(),
          summary.ownerId(),
          summary.ownerName(),
          summary.updatedAt(),
          detail.revision(),
          PolicyResponse.from(detail.policy()),
          detail.published().map(VersionResponse::from).orElse(null),
          detail.draft().map(VersionResponse::from).orElse(null));
    }
  }

  /** {@code allowedGroups} sorted, so the answer is stable. */
  record PolicyResponse(
      Visibility visibility, Classification classification, List<String> allowedGroups) {

    public PolicyResponse {
      allowedGroups = List.copyOf(allowedGroups);
    }

    static PolicyResponse from(AccessPolicy policy) {
      return new PolicyResponse(
          policy.visibility(),
          policy.classification(),
          policy.allowedGroups().stream().sorted().toList());
    }
  }

  record VersionResponse(int number, String content, Map<String, String> fieldValues) {

    public VersionResponse {
      fieldValues = Map.copyOf(fieldValues);
    }

    static VersionResponse from(KnowledgeVersion version) {
      return new VersionResponse(version.number(), version.content(), version.fieldValues());
    }
  }
}
