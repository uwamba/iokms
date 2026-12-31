package rw.ulk.iokms.knowledge.adapter.in.web;

import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.knowledge.adapter.in.web.ItemJson.DetailResponse;
import rw.ulk.iokms.knowledge.application.ItemPage;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.application.ReviewCommands;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * Review endpoints (spec D6 §1): approve, send back ({@code reject}), and the review queue. Both
 * decisions answer the item as the reviewer may see it afterwards.
 */
@RestController
class ReviewController {

  private final ReviewCommands reviews;
  private final ItemReader reader;

  ReviewController(ReviewCommands reviews, ItemReader reader) {
    this.reviews = reviews;
    this.reader = reader;
  }

  @GetMapping("/api/reviews")
  ItemPage queue(
      SignedInUser user,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return reader.awaitingReview(user, new Paging(page, size));
  }

  @PostMapping("/api/items/{id}/approve")
  DetailResponse approve(SignedInUser user, @PathVariable UUID id) {
    return reviewed(user, reviews.approve(user, new ItemId(id)));
  }

  /** The body is optional; {@code comment} tells the owner what to change. */
  @PostMapping("/api/items/{id}/reject")
  DetailResponse reject(
      SignedInUser user, @PathVariable UUID id, @RequestBody(required = false) RejectRequest body) {
    String comment = body == null ? "" : body.comment();
    return reviewed(user, reviews.sendBack(user, new ItemId(id), comment));
  }

  private DetailResponse reviewed(SignedInUser user, ItemId id) {
    return DetailResponse.from(reader.reviewed(user, id));
  }

  /** Body of {@code POST /api/items/{id}/reject}. */
  record RejectRequest(String comment) {}
}
