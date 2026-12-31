package rw.ulk.iokms.taxonomy.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.IntegrationTest;
import rw.ulk.iokms.TestData;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

@IntegrationTest
@Transactional
class JpaKnowledgeTypeRepositoryIT {

  @Autowired private KnowledgeTypeRepository types;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void aTypeAndItsFieldsSurviveTheRoundTripThroughJsonb() {
    DepartmentId it = new DepartmentId(TestData.department(jdbc));
    KnowledgeType disasterRecovery =
        KnowledgeType.create(
            it,
            "Disaster recovery",
            180,
            List.of(
                FieldDefinition.of("system", "System", FieldType.TEXT, true),
                FieldDefinition.of("hours", "Recovery time in hours", FieldType.NUMBER, true),
                FieldDefinition.choice("tier", "Tier", false, List.of("Gold", "Silver"))));

    types.save(disasterRecovery);

    assertThat(types.findById(disasterRecovery.id())).contains(disasterRecovery);
  }

  @Test
  void savingAgainReplacesTheFields() {
    DepartmentId hr = new DepartmentId(TestData.department(jdbc));
    KnowledgeType policy = KnowledgeType.create(hr, "Policy", 365, List.of());
    types.save(policy);
    KnowledgeType changed =
        new KnowledgeType(
            policy.id(),
            hr,
            "Policy",
            180,
            List.of(FieldDefinition.of("owner", "Owner", FieldType.PERSON, false)));

    types.save(changed);

    assertThat(types.findById(policy.id())).contains(changed);
  }

  @Test
  void typesAreListedByDepartmentAndInFullSortedByName() {
    DepartmentId it = new DepartmentId(TestData.department(jdbc));
    DepartmentId hr = new DepartmentId(TestData.department(jdbc));
    KnowledgeType runbook = types.save(KnowledgeType.create(it, "Runbook", 90, List.of()));
    KnowledgeType adr =
        types.save(KnowledgeType.create(it, "Architecture decision", 90, List.of()));
    KnowledgeType policy = types.save(KnowledgeType.create(hr, "Policy", 365, List.of()));

    assertThat(types.findByDepartment(it)).containsExactly(adr, runbook);
    assertThat(types.findAll()).contains(adr, runbook, policy);
    assertThat(types.findAll())
        .extracting(KnowledgeType::name)
        .isSortedAccordingTo(String::compareTo);
  }

  @Test
  void anUnknownIdFindsNothing() {
    assertThat(types.findById(KnowledgeTypeId.newId())).isEmpty();
  }
}
