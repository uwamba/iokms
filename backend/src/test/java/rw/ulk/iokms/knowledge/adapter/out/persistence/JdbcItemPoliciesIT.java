package rw.ulk.iokms.knowledge.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemPolicies;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;

@IntegrationTest
@Transactional
@Import(ItemFixtures.class)
class JdbcItemPoliciesIT {

  @Autowired private ItemFixtures fixtures;
  @Autowired private ItemPolicies policies;

  @Test
  void aPolicyIsStoredWithItsGroupsAndReadBackWithTheTypesDepartment() {
    DepartmentId hr = fixtures.department();
    KnowledgeType type = fixtures.type(hr);
    UserId owner = fixtures.user(hr, Classification.INTERNAL, "Owner");
    AccessPolicy groups =
        AccessPolicy.forGroups(Classification.CONFIDENTIAL, hr, Set.of("auditors", "hr-partners"));

    ItemId id = fixtures.draft(type, owner, groups);

    assertThat(policies.find(id)).contains(groups);
  }

  @Test
  void savingAgainReplacesThePolicy() {
    DepartmentId hr = fixtures.department();
    KnowledgeType type = fixtures.type(hr);
    UserId owner = fixtures.user(hr, Classification.INTERNAL, "Owner");
    ItemId id = fixtures.draft(type, owner, ItemFixtures.everyone(hr));
    AccessPolicy restricted = AccessPolicy.of(Visibility.DEPARTMENT, Classification.RESTRICTED, hr);

    policies.save(id, restricted);

    assertThat(policies.find(id)).contains(restricted);
  }

  @Test
  void anItemWithoutPolicyHasNone() {
    assertThat(policies.find(ItemId.newId())).isEmpty();
  }
}
