package rw.ulk.iokms.knowledge.domain;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/**
 * A knowledge item: the centre of the domain model (spec D2 §1–2).
 *
 * <p>Each lifecycle action is handed to the current {@link ItemState}. The state is asked first and
 * the new version built next; fields change only after both succeed, so a refused action or an
 * invalid value leaves the item unchanged. Who may act is checked earlier, in the use case; field
 * values are checked there too, against the item's type.
 *
 * <p>Versions are never edited. Editing a published item adds a new draft version while the
 * published one stays live, so readers never see half-finished work.
 */
// One method per lifecycle action (spec D3 §4); each is a short hand-off, so the class stays
// cohesive even though it passes PMD's default count of 10 methods.
@SuppressWarnings("PMD.TooManyMethods")
public final class KnowledgeItem {

  /** Statuses that can only be reached through an approval, so they need a published version. */
  private static final Set<ItemStatus> NEEDS_PUBLISHED =
      EnumSet.of(ItemStatus.PUBLISHED, ItemStatus.DUE_FOR_REVIEW, ItemStatus.ARCHIVED);

  private final ItemId id;
  private final KnowledgeTypeId typeId;
  private final UserId ownerId;
  private String title;
  private final List<KnowledgeVersion> versions;
  private final long revision;
  private ItemState state;
  private int publishedNumber;

  private KnowledgeItem(Snapshot snapshot) {
    this.id = Objects.requireNonNull(snapshot.id(), "id");
    this.typeId = Objects.requireNonNull(snapshot.typeId(), "typeId");
    this.ownerId = Objects.requireNonNull(snapshot.ownerId(), "ownerId");
    this.title = requireTitle(snapshot.title());
    this.state = ItemState.of(Objects.requireNonNull(snapshot.status(), "status"));
    this.versions = new ArrayList<>(requireNumberedFromOne(snapshot.versions()));
    this.publishedNumber = requirePublishedNumber(snapshot, versions.size());
    this.revision = snapshot.revision();
  }

  /** Creates a draft item with version 1. */
  public static KnowledgeItem create(
      KnowledgeTypeId typeId,
      UserId ownerId,
      String title,
      String content,
      Map<String, String> fieldValues) {
    KnowledgeVersion first =
        KnowledgeVersion.of(KnowledgeVersion.FIRST_NUMBER, content, fieldValues);
    return new KnowledgeItem(
        new Snapshot(
            ItemId.newId(), typeId, ownerId, title, ItemStatus.DRAFT, 0, List.of(first), 0));
  }

  /**
   * Rebuilds an item from stored data, checking it as strictly as a new one.
   *
   * @throws IllegalArgumentException when the data could not have been produced by the domain
   */
  public static KnowledgeItem restore(Snapshot snapshot) {
    return new KnowledgeItem(Objects.requireNonNull(snapshot, "snapshot"));
  }

  /** The item's whole state, for storage (Memento). */
  public Snapshot snapshot() {
    return new Snapshot(
        id, typeId, ownerId, title, state.status(), publishedNumber, versions(), revision);
  }

  /**
   * Revision of the stored copy this item was loaded from; 0 for a new item. The repository refuses
   * to save an item whose revision is no longer the stored one (optimistic locking).
   */
  public long revision() {
    return revision;
  }

  public ItemId id() {
    return id;
  }

  public KnowledgeTypeId typeId() {
    return typeId;
  }

  public UserId ownerId() {
    return ownerId;
  }

  public String title() {
    return title;
  }

  public ItemStatus status() {
    return state.status();
  }

  /** Every version, oldest first; an unmodifiable copy. */
  public List<KnowledgeVersion> versions() {
    return List.copyOf(versions);
  }

  /** The live version readers see, if the item was ever approved. */
  public Optional<KnowledgeVersion> publishedVersion() {
    return publishedNumber == 0 ? Optional.empty() : Optional.of(versions.get(publishedNumber - 1));
  }

  /** The version being worked on, if it is newer than the published one. */
  public Optional<KnowledgeVersion> draftVersion() {
    KnowledgeVersion latest = latest();
    return latest.number() > publishedNumber ? Optional.of(latest) : Optional.empty();
  }

  /** Replaces the draft's content; allowed only in the draft state. Keeps its number. */
  public void updateDraft(String content, Map<String, String> fieldValues) {
    ItemState next = state.updateDraft();
    KnowledgeVersion replacement = KnowledgeVersion.of(latest().number(), content, fieldValues);
    versions.set(versions.size() - 1, replacement);
    state = next;
  }

  /** Renames the item. The title belongs to the item, not to a version. */
  public void retitle(String newTitle) {
    title = requireTitle(newTitle);
  }

  public void submit() {
    state = state.submit();
  }

  /** Publishes the draft version; it replaces the previous published version. */
  public void approve() {
    state = state.approve();
    publishedNumber = latest().number();
  }

  public void sendBack() {
    state = state.sendBack();
  }

  /** Starts a new draft version; the published version stays live until the new one is approved. */
  public void edit(String content, Map<String, String> fieldValues) {
    ItemState next = state.edit();
    KnowledgeVersion draft = KnowledgeVersion.of(latest().number() + 1, content, fieldValues);
    versions.add(draft);
    state = next;
  }

  public void markDue() {
    state = state.markDue();
  }

  public void confirmValid() {
    state = state.confirmValid();
  }

  public void retire() {
    state = state.retire();
  }

  private KnowledgeVersion latest() {
    return versions.get(versions.size() - 1);
  }

  private static String requireTitle(String title) {
    if (title == null || title.isBlank()) {
      throw new IllegalArgumentException("title must not be blank");
    }
    return title.strip();
  }

  private static List<KnowledgeVersion> requireNumberedFromOne(List<KnowledgeVersion> versions) {
    if (versions == null || versions.isEmpty()) {
      throw new IllegalArgumentException("an item needs at least one version");
    }
    for (int i = 0; i < versions.size(); i++) {
      if (versions.get(i).number() != KnowledgeVersion.FIRST_NUMBER + i) {
        throw new IllegalArgumentException("versions must be numbered 1 to n without gaps");
      }
    }
    return versions;
  }

  private static int requirePublishedNumber(Snapshot snapshot, int versionCount) {
    int published = snapshot.publishedNumber();
    if (published < 0 || published > versionCount) {
      throw new IllegalArgumentException("publishedNumber out of range: " + published);
    }
    if (published == 0 && NEEDS_PUBLISHED.contains(snapshot.status())) {
      throw new IllegalArgumentException(snapshot.status() + " needs a published version");
    }
    return published;
  }

  /**
   * An item's whole state, as stored.
   *
   * @param publishedNumber number of the live version; 0 when never approved
   * @param versions all versions, oldest first
   * @param revision concurrency token of the stored copy; 0 for a new item
   */
  public record Snapshot(
      ItemId id,
      KnowledgeTypeId typeId,
      UserId ownerId,
      String title,
      ItemStatus status,
      int publishedNumber,
      List<KnowledgeVersion> versions,
      long revision) {

    public Snapshot {
      versions = versions == null ? List.of() : List.copyOf(versions);
    }
  }
}
