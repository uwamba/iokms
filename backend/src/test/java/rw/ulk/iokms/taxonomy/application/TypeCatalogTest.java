package rw.ulk.iokms.taxonomy.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

class TypeCatalogTest {

  private static final DepartmentId IT = DepartmentId.newId();
  private static final DepartmentId HR = DepartmentId.newId();

  private final List<KnowledgeType> all =
      List.of(
          KnowledgeType.create(IT, "Runbook", 90, List.of()),
          KnowledgeType.create(HR, "Policy", 365, List.of()),
          KnowledgeType.create(IT, "Architecture decision", 365, List.of()));

  private final KnowledgeTypeRepository repository =
      new KnowledgeTypeRepository() {
        @Override
        public KnowledgeType save(KnowledgeType type) {
          return type;
        }

        @Override
        public Optional<KnowledgeType> findById(KnowledgeTypeId id) {
          return Optional.empty();
        }

        @Override
        public List<KnowledgeType> findByDepartment(DepartmentId department) {
          return all.stream()
              .filter(t -> t.departmentId().equals(department))
              .sorted(Comparator.comparing(KnowledgeType::name))
              .toList();
        }

        @Override
        public List<KnowledgeType> findAll() {
          return all;
        }
      };

  private final TypeCatalog catalog = new TypeCatalog(repository);

  @Test
  void aUserGetsTheTypesOfTheirDepartment() {
    assertThat(catalog.usableBy(Optional.of(IT), false))
        .extracting(KnowledgeType::name)
        .containsExactly("Architecture decision", "Runbook");
  }

  @Test
  void aUserWithoutDepartmentGetsNone() {
    assertThat(catalog.usableBy(Optional.empty(), false)).isEmpty();
  }

  @Test
  void anAdministratorGetsEveryType() {
    assertThat(catalog.usableBy(Optional.empty(), true)).hasSize(3);
  }

  @Test
  void needsARepository() {
    assertThatThrownBy(() -> new TypeCatalog(null)).isInstanceOf(NullPointerException.class);
  }
}
