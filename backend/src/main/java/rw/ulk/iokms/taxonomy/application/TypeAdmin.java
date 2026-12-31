package rw.ulk.iokms.taxonomy.application;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.ulk.iokms.access.application.AdminOnly;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/**
 * Administrators define each department's knowledge types as data, without a code change (spec D2
 * §3). A type's existing fields keep their key and type, because items may already store values
 * under them; labels may be renamed and fields added at the end.
 */
@Service
@Transactional
public class TypeAdmin {

  private final KnowledgeTypeRepository types;
  private final Departments departments;
  private final AuditRecorder audit;

  public TypeAdmin(KnowledgeTypeRepository types, Departments departments, AuditRecorder audit) {
    this.types = types;
    this.departments = departments;
    this.audit = audit;
  }

  /**
   * @throws rw.ulk.iokms.shared.domain.Forbidden without the admin role
   * @throws NotFound when the department does not exist
   * @throws InvalidFieldValues with every problem in the input
   */
  public KnowledgeType create(SignedInUser admin, DepartmentId department, TypeInput input) {
    AdminOnly.require(admin);
    if (!departments.exists(department)) {
      throw new NotFound("Department " + department.value());
    }
    requireValid(input, Optional.empty());
    KnowledgeType saved =
        types.save(
            KnowledgeType.create(department, input.name(), input.reviewCycleDays(), fields(input)));
    audit.record(admin.id(), "TYPE_CREATED", subject(saved.id()));
    return saved;
  }

  /**
   * @throws rw.ulk.iokms.shared.domain.Forbidden without the admin role
   * @throws NotFound when the type does not exist
   * @throws InvalidFieldValues with every problem in the input, including changed keys or types
   */
  public KnowledgeType update(SignedInUser admin, KnowledgeTypeId id, TypeInput input) {
    AdminOnly.require(admin);
    KnowledgeType current =
        types.findById(id).orElseThrow(() -> new NotFound("Type " + id.value()));
    requireValid(input, Optional.of(current));
    KnowledgeType saved =
        types.save(
            new KnowledgeType(
                id, current.departmentId(), input.name(), input.reviewCycleDays(), fields(input)));
    audit.record(admin.id(), "TYPE_UPDATED", subject(id));
    return saved;
  }

  /**
   * @throws rw.ulk.iokms.shared.domain.Forbidden without the admin role
   */
  @Transactional(readOnly = true)
  public List<DepartmentSummary> departments(SignedInUser admin) {
    AdminOnly.require(admin);
    return departments.all();
  }

  private static void requireValid(TypeInput input, Optional<KnowledgeType> existing) {
    List<FieldError> errors = TypeInputCheck.errors(input, existing);
    if (!errors.isEmpty()) {
      throw new InvalidFieldValues(errors);
    }
  }

  private static List<FieldDefinition> fields(TypeInput input) {
    return input.fields().stream().map(TypeInputCheck::definition).toList();
  }

  private static String subject(KnowledgeTypeId id) {
    return "type:" + id.value();
  }
}
