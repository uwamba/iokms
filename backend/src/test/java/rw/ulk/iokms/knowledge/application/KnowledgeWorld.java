package rw.ulk.iokms.knowledge.application;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.application.UserProfile;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.audit.domain.AuditEvent;
import rw.ulk.iokms.audit.domain.AuditLog;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem;
import rw.ulk.iokms.knowledge.domain.KnowledgeItem.Snapshot;
import rw.ulk.iokms.knowledge.domain.KnowledgeItemRepository;
import rw.ulk.iokms.knowledge.domain.Review;
import rw.ulk.iokms.knowledge.domain.StaleItemException;
import rw.ulk.iokms.notification.application.Notification;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeRepository;

/**
 * The knowledge use cases wired to in-memory ports: real services, fake storage. Two departments,
 * one type each, and four users.
 */
final class KnowledgeWorld {

  static final DepartmentId IT = DepartmentId.newId();
  static final DepartmentId HR = DepartmentId.newId();
  static final Instant NOW = Instant.parse("2026-12-30T08:00:00Z");

  /** Author in IT. */
  static final SignedInUser ALICE = user("alice", "author");

  /** Reviewer in IT. */
  static final SignedInUser BOB = user("bob", "reviewer");

  /** Author in HR. */
  static final SignedInUser CAROL = user("carol", "author");

  /** Author and reviewer in IT: may review others' items, never their own. */
  static final SignedInUser ERIN =
      new SignedInUser(
          new UserId("kc-erin"), "erin", "erin", Set.of("reader", "author", "reviewer"), Set.of());

  /** Reviewer in HR: the policy of an IT department item keeps them out. */
  static final SignedInUser FRANK = user("frank", "reviewer");

  /** Admin in IT. */
  static final SignedInUser GINA = user("gina", "admin");

  /** Admin in HR: the policy of an IT department item keeps them out. */
  static final SignedInUser HENRY = user("henry", "admin");

  /** Reader in IT, no other role. */
  static final SignedInUser DAN = user("dan", "reader");

  final KnowledgeType runbook =
      KnowledgeType.create(
          IT,
          "Runbook",
          90,
          List.of(FieldDefinition.of("hours", "Recovery time in hours", FieldType.NUMBER, true)));
  final KnowledgeType hrPolicy = KnowledgeType.create(HR, "HR policy", 365, List.of());

  final FakeItems items = new FakeItems();
  final FakeTypes types = new FakeTypes();
  final FakePolicies policies = new FakePolicies();
  final FakeQueries queries = new FakeQueries();
  final FakeAuditLog auditLog = new FakeAuditLog();
  final FakeReviews reviewLog = new FakeReviews();
  final Map<UserId, UserProfile> profiles = new HashMap<>();

  final CurrentUserService users =
      new CurrentUserService((id, name) -> profiles.getOrDefault(id, UserProfile.newcomer()));
  final AuditRecorder audit = new AuditRecorder(auditLog, Clock.fixed(NOW, ZoneOffset.UTC));
  final ItemAccess access = new ItemAccess(items, policies, users);
  final ItemReader reader = new ItemReader(access, queries);
  final List<Job> outbox = new ArrayList<>();
  final PolicyUpdates policyUpdates = new PolicyUpdates(policies, outbox::add);
  final ItemCommands commands = new ItemCommands(access, items, types, policyUpdates, audit);
  final ReviewSchedule schedule = new ReviewSchedule(types, Clock.fixed(NOW, ZoneOffset.UTC));
  final ReviewHistory history = new ReviewHistory(reviewLog, schedule);
  final ReviewCommands reviews = new ReviewCommands(access, items, history, outbox::add, audit);
  final UpkeepCommands upkeep = new UpkeepCommands(access, items, history, outbox::add, audit);
  final List<Notification> notifications = new ArrayList<>();
  final ReviewDueCheck dueCheck = new ReviewDueCheck(items, outbox::add, audit, notifications::add);

  KnowledgeWorld() {
    types.save(runbook);
    types.save(hrPolicy);
    profiles.put(ALICE.id(), profile(IT, "IT", Classification.CONFIDENTIAL));
    profiles.put(BOB.id(), profile(IT, "IT", Classification.CONFIDENTIAL));
    profiles.put(CAROL.id(), profile(HR, "HR", Classification.INTERNAL));
    profiles.put(DAN.id(), profile(IT, "IT", Classification.INTERNAL));
    profiles.put(ERIN.id(), profile(IT, "IT", Classification.CONFIDENTIAL));
    profiles.put(FRANK.id(), profile(HR, "HR", Classification.RESTRICTED));
    profiles.put(GINA.id(), profile(IT, "IT", Classification.INTERNAL));
    profiles.put(HENRY.id(), profile(HR, "HR", Classification.RESTRICTED));
  }

  static SignedInUser user(String name, String role) {
    return new SignedInUser(
        new UserId("kc-" + name),
        name,
        name,
        "reader".equals(role) ? Set.of(role) : Set.of("reader", role),
        Set.of());
  }

  private static UserProfile profile(
      DepartmentId department, String name, Classification clearance) {
    return new UserProfile(Optional.of(department), name, clearance);
  }

  static ItemInput.PolicyInput everyone() {
    return new ItemInput.PolicyInput(Visibility.ORGANIZATION, Classification.INTERNAL, Set.of());
  }

  static ItemInput runbookInput(String title, String hours) {
    return new ItemInput(title, "Restore from backup", Map.of("hours", hours), everyone());
  }

  /** Alice's IT runbook, still a draft. */
  ItemId aliceDraft() {
    return commands.create(ALICE, runbook.id(), runbookInput("Core database recovery", "4"));
  }

  /** Alice's IT runbook, submitted and approved. */
  ItemId alicePublished() {
    ItemId id = aliceDraft();
    KnowledgeItem item = items.findById(id).orElseThrow();
    item.submit();
    item.approve();
    items.save(item);
    return id;
  }

  /** Alice's IT runbook, published and then flagged as due for review. */
  ItemId aliceDue() {
    ItemId id = alicePublished();
    KnowledgeItem item = items.findById(id).orElseThrow();
    item.markDue();
    items.save(item);
    return id;
  }

  /** Alice's runbook kept inside the IT department, published. */
  ItemId aliceDepartmentOnly() {
    ItemId id =
        commands.create(
            ALICE,
            runbook.id(),
            new ItemInput(
                "Firewall rules",
                "Allow port 443",
                Map.of("hours", "1"),
                new ItemInput.PolicyInput(
                    Visibility.DEPARTMENT, Classification.INTERNAL, Set.of())));
    KnowledgeItem item = items.findById(id).orElseThrow();
    item.submit();
    item.approve();
    items.save(item);
    return id;
  }

  /** Alice's IT runbook, submitted for review. */
  ItemId aliceSubmitted() {
    ItemId id = aliceDraft();
    commands.submit(ALICE, id);
    return id;
  }

  KnowledgeItem stored(ItemId id) {
    return items.findById(id).orElseThrow();
  }

  List<String> auditActions() {
    return auditLog.events.stream().map(event -> event.entry().action()).toList();
  }

  /** Counts each save as a new revision and refuses a stale copy, like the JPA adapter. */
  static final class FakeItems implements KnowledgeItemRepository {
    final Map<ItemId, Snapshot> rows = new HashMap<>();

    @Override
    public KnowledgeItem save(KnowledgeItem item) {
      Snapshot s = item.snapshot();
      long storedRevision = rows.containsKey(s.id()) ? rows.get(s.id()).revision() : 0;
      if (storedRevision != s.revision()) {
        throw new StaleItemException(s.id(), s.revision());
      }
      Snapshot next =
          new Snapshot(
              s.id(),
              s.typeId(),
              s.ownerId(),
              s.title(),
              s.status(),
              s.publishedNumber(),
              s.versions(),
              s.revision() + 1);
      rows.put(s.id(), next);
      return KnowledgeItem.restore(next);
    }

    @Override
    public Optional<KnowledgeItem> findById(ItemId id) {
      return Optional.ofNullable(rows.get(id)).map(KnowledgeItem::restore);
    }
  }

  static final class FakeTypes implements KnowledgeTypeRepository {
    final Map<KnowledgeTypeId, KnowledgeType> rows = new HashMap<>();

    @Override
    public KnowledgeType save(KnowledgeType type) {
      rows.put(type.id(), type);
      return type;
    }

    @Override
    public Optional<KnowledgeType> findById(KnowledgeTypeId id) {
      return Optional.ofNullable(rows.get(id));
    }

    @Override
    public List<KnowledgeType> findByDepartment(DepartmentId department) {
      return rows.values().stream().filter(t -> t.departmentId().equals(department)).toList();
    }

    @Override
    public List<KnowledgeType> findAll() {
      return List.copyOf(rows.values());
    }
  }

  static final class FakePolicies implements ItemPolicies {
    final Map<ItemId, AccessPolicy> rows = new HashMap<>();

    @Override
    public void save(ItemId item, AccessPolicy policy) {
      rows.put(item, policy);
    }

    @Override
    public Optional<AccessPolicy> find(ItemId item) {
      return Optional.ofNullable(rows.get(item));
    }
  }

  /** Answers summaries from the fake items; records what lists were asked for. */
  final class FakeQueries implements ItemQueries {
    final List<String> calls = new ArrayList<>();

    @Override
    public ItemPage visibleTo(Viewer viewer, Optional<ItemStatus> status, Paging paging) {
      calls.add("visible " + viewer.userId().value() + " " + status + " " + paging);
      return new ItemPage(List.of(), 0);
    }

    @Override
    public ItemPage awaitingReview(Viewer viewer, Paging paging) {
      calls.add("review " + viewer.userId().value() + " " + paging);
      return new ItemPage(List.of(), 0);
    }

    @Override
    public Optional<ItemSummary> summary(ItemId id) {
      return items
          .findById(id)
          .map(item ->
              new ItemSummary(
                  id.value().toString(),
                  item.title(),
                  item.typeId().value().toString(),
                  types.findById(item.typeId()).orElseThrow().name(),
                  item.status(),
                  item.ownerId().value(),
                  item.ownerId().value(),
                  NOW));
    }
  }

  /** Keeps decisions and review dates in memory. */
  static final class FakeReviews implements ReviewLog {
    final List<Review> decisions = new ArrayList<>();
    final Map<ItemId, Instant> dueDates = new HashMap<>();

    @Override
    public void record(Review review) {
      decisions.add(review);
    }

    @Override
    public void scheduleNextReview(ItemId item, Instant dueAt) {
      dueDates.put(item, dueAt);
    }
  }

  /** Keeps events in a list; notes whether the append lock was taken first. */
  static final class FakeAuditLog implements AuditLog {
    final List<AuditEvent> events = new ArrayList<>();
    int locks;

    @Override
    public void append(AuditEvent event) {
      if (locks <= events.size()) {
        throw new IllegalStateException("append without lock");
      }
      events.add(event);
    }

    @Override
    public void lockForAppend() {
      locks++;
    }

    @Override
    public Optional<AuditEvent> last() {
      return events.isEmpty() ? Optional.empty() : Optional.of(events.get(events.size() - 1));
    }

    @Override
    public List<AuditEvent> allInOrder() {
      return List.copyOf(events);
    }
  }
}
