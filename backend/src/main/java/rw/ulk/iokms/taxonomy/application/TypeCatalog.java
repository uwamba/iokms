package rw.ulk.iokms.taxonomy.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/** Which knowledge types a user may create items with (spec D2 §3). */
@Service
public final class TypeCatalog {

  private final KnowledgeTypeRepository types;

  public TypeCatalog(KnowledgeTypeRepository types) {
    this.types = Objects.requireNonNull(types, "types");
  }

  /**
   * The types of the user's own department, sorted by name; every type for an administrator. A user
   * without a department gets none.
   */
  public List<KnowledgeType> usableBy(Optional<DepartmentId> department, boolean administrator) {
    if (administrator) {
      return types.findAll();
    }
    return department.map(types::findByDepartment).orElse(List.of());
  }
}
