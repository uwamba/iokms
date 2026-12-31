package rw.ulk.iokms.knowledge.adapter.in.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.adapter.in.web.ItemJson.CreateRequest;
import rw.ulk.iokms.knowledge.adapter.in.web.ItemJson.DetailResponse;
import rw.ulk.iokms.knowledge.adapter.in.web.ItemJson.UpdateRequest;
import rw.ulk.iokms.knowledge.application.ItemCommands;
import rw.ulk.iokms.knowledge.application.ItemPage;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/**
 * {@code /api/items} (spec D6 §1). Each change goes to {@link ItemCommands}, and the answer is then
 * read through {@link ItemReader}, so every call answers the same {@code ItemDetail}.
 */
@RestController
@RequestMapping("/api/items")
class ItemController {

  private final ItemReader reader;
  private final ItemCommands commands;

  ItemController(ItemReader reader, ItemCommands commands) {
    this.reader = reader;
    this.commands = commands;
  }

  @GetMapping
  ItemPage list(
      SignedInUser user,
      @RequestParam(required = false) ItemStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return reader.list(user, Optional.ofNullable(status), new Paging(page, size));
  }

  @GetMapping("/{id}")
  DetailResponse get(SignedInUser user, @PathVariable UUID id) {
    return detail(user, new ItemId(id));
  }

  @PostMapping
  ResponseEntity<DetailResponse> create(SignedInUser user, @Valid @RequestBody CreateRequest body) {
    ItemId id = commands.create(user, new KnowledgeTypeId(body.typeId()), body.input());
    return ResponseEntity.created(URI.create("/api/items/" + id.value())).body(detail(user, id));
  }

  @PutMapping("/{id}")
  DetailResponse update(
      SignedInUser user, @PathVariable UUID id, @Valid @RequestBody UpdateRequest body) {
    return detail(user, commands.update(user, new ItemId(id), body.input(), body.revision()));
  }

  @PostMapping("/{id}/submit")
  DetailResponse submit(SignedInUser user, @PathVariable UUID id) {
    return detail(user, commands.submit(user, new ItemId(id)));
  }

  private DetailResponse detail(SignedInUser user, ItemId id) {
    return DetailResponse.from(reader.get(user, id));
  }
}
