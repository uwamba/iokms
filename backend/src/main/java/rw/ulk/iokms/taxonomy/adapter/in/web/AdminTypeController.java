package rw.ulk.iokms.taxonomy.adapter.in.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.taxonomy.adapter.in.web.TypeController.TypeResponse;
import rw.ulk.iokms.taxonomy.application.DepartmentSummary;
import rw.ulk.iokms.taxonomy.application.TypeAdmin;
import rw.ulk.iokms.taxonomy.application.TypeInput;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** Administration of departments' knowledge types ({@code docs/api-contract.md}). */
@RestController
class AdminTypeController {

  private final TypeAdmin admin;

  AdminTypeController(TypeAdmin admin) {
    this.admin = admin;
  }

  @GetMapping("/api/departments")
  List<DepartmentSummary> departments(SignedInUser user) {
    return admin.departments(user);
  }

  @PostMapping("/api/departments/{id}/types")
  ResponseEntity<TypeResponse> create(
      SignedInUser user, @PathVariable UUID id, @RequestBody TypeInput input) {
    KnowledgeType created = admin.create(user, new DepartmentId(id), input);
    return ResponseEntity.created(URI.create("/api/types/" + created.id().value()))
        .body(TypeResponse.from(created));
  }

  @PutMapping("/api/types/{id}")
  TypeResponse update(SignedInUser user, @PathVariable UUID id, @RequestBody TypeInput input) {
    return TypeResponse.from(admin.update(user, new KnowledgeTypeId(id), input));
  }
}
