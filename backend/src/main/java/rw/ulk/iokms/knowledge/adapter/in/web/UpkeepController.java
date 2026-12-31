package rw.ulk.iokms.knowledge.adapter.in.web;

import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.adapter.in.web.ItemJson.DetailResponse;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.UpkeepCommands;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The owner's answer to a review reminder: still valid, or retired (spec D4 §4). */
@RestController
class UpkeepController {

  private final UpkeepCommands upkeep;
  private final ItemReader reader;

  UpkeepController(UpkeepCommands upkeep, ItemReader reader) {
    this.upkeep = upkeep;
    this.reader = reader;
  }

  @PostMapping("/api/items/{id}/confirm")
  DetailResponse confirm(SignedInUser user, @PathVariable UUID id) {
    return DetailResponse.from(reader.kept(user, upkeep.confirm(user, new ItemId(id))));
  }

  @PostMapping("/api/items/{id}/retire")
  DetailResponse retire(SignedInUser user, @PathVariable UUID id) {
    return DetailResponse.from(reader.kept(user, upkeep.retire(user, new ItemId(id))));
  }
}
