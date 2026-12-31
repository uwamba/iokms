package rw.ulk.iokms.taxonomy.adapter.in.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.application.Roles;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.taxonomy.application.TypeCatalog;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;

/** {@code GET /api/types}: the types the user may create items with, for the item editor. */
@RestController
@RequestMapping("/api/types")
class TypeController {

  private final TypeCatalog catalog;
  private final CurrentUserService users;

  TypeController(TypeCatalog catalog, CurrentUserService users) {
    this.catalog = catalog;
    this.users = users;
  }

  @GetMapping
  List<TypeResponse> types(SignedInUser user) {
    return catalog.usableBy(users.viewer(user).department(), user.hasRole(Roles.ADMIN)).stream()
        .map(TypeResponse::from)
        .toList();
  }

  /** The type in the shape of {@code docs/api-contract.md}. */
  record TypeResponse(
      String id,
      String departmentId,
      String name,
      int reviewCycleDays,
      List<FieldDefinition> fields) {

    static TypeResponse from(KnowledgeType type) {
      return new TypeResponse(
          type.id().value().toString(),
          type.departmentId().value().toString(),
          type.name(),
          type.reviewCycleDays(),
          type.fields());
    }
  }
}
