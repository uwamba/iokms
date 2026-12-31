package rw.ulk.iokms.knowledge.adapter.out.persistence;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.knowledge.application.ItemPolicies;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/** Stores departments, users, types and items for the knowledge integration tests. */
@TestComponent
class ItemFixtures {

  @Autowired private JdbcTemplate jdbc;
  @Autowired private KnowledgeTypeRepository types;
  @Autowired private KnowledgeItemRepository items;
  @Autowired private ItemPolicies policies;

  DepartmentId department() {
    return new DepartmentId(TestData.department(jdbc));
  }

  /** A user of the department with the given clearance and display name. */
  UserId user(DepartmentId department, Classification clearance, String name) {
    String id = TestData.user(jdbc, department.value());
    jdbc.update(
        "UPDATE app_user SET clearance = ?, display_name = ? WHERE id = ?",
        clearance.name(),
        name,
        id);
    return new UserId(id);
  }

  KnowledgeType type(DepartmentId department) {
    return types.save(KnowledgeType.create(department, "Type " + UUID.randomUUID(), 30, List.of()));
  }

  ItemId draft(KnowledgeType type, UserId owner, AccessPolicy policy) {
    KnowledgeItem item = KnowledgeItem.create(type.id(), owner, "Draft", "body", Map.of());
    items.save(item);
    policies.save(item.id(), policy);
    return item.id();
  }

  ItemId published(KnowledgeType type, UserId owner, AccessPolicy policy) {
    ItemId id = draft(type, owner, policy);
    KnowledgeItem item = items.findById(id).orElseThrow();
    item.submit();
    item.approve();
    items.save(item);
    return id;
  }

  ItemId submitted(KnowledgeType type, UserId owner, AccessPolicy policy) {
    ItemId id = draft(type, owner, policy);
    KnowledgeItem item = items.findById(id).orElseThrow();
    item.submit();
    items.save(item);
    return id;
  }

  void retire(ItemId id) {
    KnowledgeItem item = items.findById(id).orElseThrow();
    item.retire();
    items.save(item);
  }

  static AccessPolicy everyone(DepartmentId department) {
    return AccessPolicy.of(
        rw.ulk.iokms.access.domain.Visibility.ORGANIZATION, Classification.INTERNAL, department);
  }
}
