package rw.ulk.iokms.knowledge.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.Roles;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.knowledge.application.ItemInput.PolicyInput;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.knowledge.domain.StaleItemException;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.FieldValuesValidator;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/**
 * Creating, changing and submitting items: the write side of the knowledge module.
 *
 * <p>Each command runs in one transaction with its audit entry. It returns only the item id; the
 * caller reads the result through {@link ItemReader}.
 */
@Service
@Transactional
public class ItemCommands {

  private final ItemAccess access;
  private final KnowledgeItemRepository items;
  private final KnowledgeTypeRepository types;
  private final PolicyUpdates policies;
  private final AuditRecorder audit;
  private final FieldValuesValidator validator = new FieldValuesValidator();

  public ItemCommands(
      ItemAccess access,
      KnowledgeItemRepository items,
      KnowledgeTypeRepository types,
      PolicyUpdates policies,
      AuditRecorder audit) {
    this.access = access;
    this.items = items;
    this.types = types;
    this.policies = policies;
    this.audit = audit;
  }

  /**
   * Creates a draft with version 1.
   *
   * @throws Forbidden without the author role, or for a type of another department
   * @throws InvalidFieldValues for an unknown type, a blank title, bad field values or policy
   */
  public ItemId create(SignedInUser user, KnowledgeTypeId typeId, ItemInput input) {
    if (!user.hasRole(Roles.AUTHOR)) {
      throw new Forbidden("Only authors can create items");
    }
    KnowledgeType type =
        types
            .findById(typeId)
            .orElseThrow(() -> invalid(new FieldError("typeId", "is not a known type")));
    if (!access.viewer(user).department().equals(Optional.of(type.departmentId()))) {
      throw new Forbidden("Items can only be created with your own department's types");
    }
    AccessPolicy policy = checked(type, input);
    KnowledgeItem item =
        KnowledgeItem.create(
            type.id(), user.id(), input.title(), input.content(), input.fieldValues());
    items.save(item);
    policies.save(item, policy);
    audit.record(user.id(), "ITEM_CREATED", subject(item.id()));
    return item.id();
  }

  /**
   * Changes the item: replaces the draft in the draft state, or starts a new draft version of a
   * published item while the published one stays live.
   *
   * @param revision the revision the user's copy was read at
   * @throws StaleItemException when someone else changed the item since that revision
   */
  public ItemId update(SignedInUser user, ItemId id, ItemInput input, long revision) {
    KnowledgeItem item = access.loadOwn(user, id).item();
    if (item.revision() != revision) {
      throw new StaleItemException(id, revision);
    }
    KnowledgeType type =
        types
            .findById(item.typeId())
            .orElseThrow(() -> new IllegalStateException("type of item " + id.value()));
    AccessPolicy policy = checked(type, input);
    if (item.status() == ItemStatus.PUBLISHED) {
      item.edit(input.content(), input.fieldValues());
    } else {
      item.updateDraft(input.content(), input.fieldValues());
    }
    item.retitle(input.title());
    items.save(item);
    policies.save(item, policy);
    audit.record(user.id(), "ITEM_UPDATED", subject(id));
    return id;
  }

  /** Sends the owner's draft to the reviewers. */
  public ItemId submit(SignedInUser user, ItemId id) {
    KnowledgeItem item = access.loadOwn(user, id).item();
    item.submit();
    items.save(item);
    audit.record(user.id(), "ITEM_SUBMITTED", subject(id));
    return id;
  }

  /** Checks everything the author typed at once, so the editor can show every problem. */
  private AccessPolicy checked(KnowledgeType type, ItemInput input) {
    List<FieldError> errors = new ArrayList<>();
    if (input.title() == null || input.title().isBlank()) {
      errors.add(new FieldError("title", "must not be blank"));
    }
    errors.addAll(validator.errors(type, input.fieldValues()));
    Optional<AccessPolicy> policy = policyOf(type, input.policy(), errors);
    if (!errors.isEmpty()) {
      throw new InvalidFieldValues(errors);
    }
    return policy.orElseThrow();
  }

  private static Optional<AccessPolicy> policyOf(
      KnowledgeType type, PolicyInput input, List<FieldError> errors) {
    if (input == null || input.visibility() == null || input.classification() == null) {
      errors.add(new FieldError("policy", "needs a visibility and a classification"));
      return Optional.empty();
    }
    try {
      return Optional.of(input.toPolicy(type.departmentId()));
    } catch (IllegalArgumentException e) {
      errors.add(new FieldError("policy", e.getMessage()));
      return Optional.empty();
    }
  }

  private static InvalidFieldValues invalid(FieldError error) {
    return new InvalidFieldValues(List.of(error));
  }

  static String subject(ItemId id) {
    return "item:" + id.value();
  }
}
