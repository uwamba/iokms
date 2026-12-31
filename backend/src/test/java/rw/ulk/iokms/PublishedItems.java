package rw.ulk.iokms;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemCommands;
import rw.ulk.iokms.knowledge.application.ItemInput;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.ReviewCommands;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/**
 * Makes real published items through the use cases, for tests of what follows publication: a fresh
 * department with a type, an author and a reviewer.
 */
@TestComponent
public class PublishedItems {

  @Autowired private ItemCommands commands;
  @Autowired private ItemReader reader;
  @Autowired private ReviewCommands reviews;
  @Autowired private KnowledgeTypeRepository types;
  @Autowired private JdbcTemplate jdbc;

  private SignedInUser author;
  private SignedInUser reviewer;
  private KnowledgeType type;

  /** A new department with its own type and people; call once per test. */
  public void freshDepartment() {
    UUID department = TestData.department(jdbc);
    type =
        types.save(
            KnowledgeType.create(
                new DepartmentId(department), "Runbook " + department, 90, List.of()));
    author = signedIn(TestData.user(jdbc, department), "author");
    reviewer = signedIn(TestData.user(jdbc, department), "reviewer");
  }

  public SignedInUser author() {
    return author;
  }

  /**
   * Department-wide input. Items stay inside the test's fresh department, so tests that commit them
   * never show up in another test's lists.
   */
  public static ItemInput input(String content, Classification classification) {
    return new ItemInput(
        "Core database recovery",
        content,
        Map.of(),
        new ItemInput.PolicyInput(Visibility.DEPARTMENT, classification, Set.of()));
  }

  /** A draft, never submitted. */
  public ItemId draft(String content) {
    return commands.create(author, type.id(), input(content, Classification.INTERNAL));
  }

  /** A draft, submitted and approved. */
  public ItemId published(String content) {
    ItemId id = draft(content);
    approve(id);
    return id;
  }

  /** Submits the item's draft and approves it. */
  public void approve(ItemId id) {
    commands.submit(author, id);
    reviews.approve(reviewer, id);
  }

  /** The item's stored revision, which an update must name. */
  public long revision(ItemId id) {
    return reader.get(author, id).revision();
  }

  /** A new version of a published item, submitted and approved. */
  public void republish(ItemId id, String content) {
    commands.update(author, id, input(content, Classification.INTERNAL), revision(id));
    commands.submit(author, id);
    reviews.approve(reviewer, id);
  }

  /** Changes the item's classification in a new draft; the published version stays live. */
  public void changeClassification(ItemId id, Classification classification) {
    commands.update(author, id, input("Draft text", classification), revision(id));
  }

  private static SignedInUser signedIn(String id, String role) {
    return new SignedInUser(new UserId(id), id, id, Set.of("reader", role), Set.of());
  }
}
