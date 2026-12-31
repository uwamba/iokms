package rw.ulk.iokms.knowledge.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static rw.ulk.iokms.knowledge.application.KnowledgeWorld.ALICE;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.notification.application.Notification;
import rw.ulk.iokms.notification.application.NotificationKind;

class ReviewDueCheckTest {

  private static final Instant NIGHT = Instant.parse("2026-12-31T00:00:00Z");

  private final KnowledgeWorld world = new KnowledgeWorld();

  /** Due items as listed; {@code broken} items make the check fail as a database error would. */
  private final List<ItemId> fallen = new ArrayList<>();

  private final List<ItemId> stillDue = new ArrayList<>();
  private final List<Instant> asked = new ArrayList<>();
  private final List<ItemId> broken = new ArrayList<>();

  private final DueItems dueItems =
      new DueItems() {
        @Override
        public List<ItemId> fallenDue(Instant now) {
          asked.add(now);
          return fallen;
        }

        @Override
        public List<ItemId> stillDue() {
          return stillDue;
        }
      };

  private final ReviewDueCheck check =
      new ReviewDueCheck(world.items, world.outbox::add, world.audit, world.notifications::add) {
        @Override
        public boolean flag(ItemId id) {
          if (broken.contains(id)) {
            throw new IllegalStateException("database hiccup");
          }
          return super.flag(id);
        }
      };

  private final NightlyReviewHandler handler =
      new NightlyReviewHandler(dueItems, check, Clock.fixed(NIGHT, ZoneOffset.UTC));

  private static Job nightlyJob() {
    return Job.of(JobType.NIGHTLY_REVIEW, UUID.randomUUID(), Map.of());
  }

  private List<Job> rescoreJobs() {
    return world.outbox.stream().filter(job -> job.type() == JobType.TRUST_REFRESH).toList();
  }

  @Test
  void aPublishedItemPastItsReviewDateIsFlaggedRescoredAndItsOwnerTold() {
    ItemId id = world.alicePublished();

    assertThat(world.dueCheck.flag(id)).isTrue();

    assertThat(world.stored(id).status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    assertThat(world.outbox).extracting(Job::type).containsExactly(JobType.TRUST_REFRESH);
    assertThat(world.auditActions()).endsWith("ITEM_MARKED_DUE");
    assertThat(world.auditLog.last().orElseThrow().entry().actor())
        .isEqualTo(ReviewDueCheck.SYSTEM);
    assertThat(world.notifications)
        .containsExactly(
            new Notification(
                ALICE.id(),
                NotificationKind.REVIEW_DUE,
                id.value(),
                "\"Core database recovery\" is due for review. Confirm that it is still valid,"
                    + " or retire it."));
  }

  @Test
  void anItemThatIsNoLongerPublishedIsLeftAloneSoTheOwnerIsToldOnce() {
    ItemId due = world.aliceDue();
    ItemId draft = world.aliceDraft();

    assertThat(world.dueCheck.flag(due)).isFalse();
    assertThat(world.dueCheck.flag(draft)).isFalse();
    assertThat(world.dueCheck.flag(new ItemId(UUID.randomUUID()))).isFalse();

    assertThat(world.notifications).isEmpty();
    assertThat(world.outbox).isEmpty();
    assertThat(world.stored(draft).status()).isEqualTo(ItemStatus.DRAFT);
  }

  @Test
  void theNightlyJobFlagsEveryFallenItemAndRescoresThoseAlreadyDue() {
    ItemId first = world.alicePublished();
    ItemId second = world.alicePublished();
    ItemId oldDue = world.aliceDue();
    fallen.addAll(List.of(first, second));
    stillDue.addAll(List.of(oldDue));

    handler.handle(nightlyJob());

    assertThat(asked).containsExactly(NIGHT);
    assertThat(world.stored(first).status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    assertThat(world.stored(second).status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    assertThat(world.notifications).hasSize(2);
    assertThat(rescoreJobs())
        .extracting(Job::subjectId)
        .containsExactly(first.value(), second.value(), oldDue.value());
  }

  @Test
  void anItemFlaggedTonightIsRescoredOnceNotTwice() {
    ItemId id = world.alicePublished();
    fallen.add(id);
    stillDue.add(id);

    handler.handle(nightlyJob());

    assertThat(rescoreJobs()).extracting(Job::subjectId).containsExactly(id.value());
  }

  @Test
  void oneFailingItemDoesNotStopTheOthersAndTheJobFailsSoItIsRetried() {
    ItemId bad = world.alicePublished();
    ItemId good = world.alicePublished();
    fallen.addAll(List.of(bad, good));
    broken.add(bad);

    assertThatThrownBy(() -> handler.handle(nightlyJob()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("1 of 2 due items could not be flagged");

    assertThat(world.stored(good).status()).isEqualTo(ItemStatus.DUE_FOR_REVIEW);
    assertThat(world.stored(bad).status()).isEqualTo(ItemStatus.PUBLISHED);
    assertThat(world.notifications).hasSize(1);
  }

  @Test
  void runningTheNightTwiceChangesNothingMore() {
    ItemId id = world.alicePublished();
    fallen.add(id);

    handler.handle(nightlyJob());
    handler.handle(nightlyJob());

    assertThat(world.notifications).hasSize(1);
    assertThat(world.auditActions().stream().filter("ITEM_MARKED_DUE"::equals)).hasSize(1);
  }

  @Test
  void aQuietNightDoesNothing() {
    handler.handle(nightlyJob());

    assertThat(handler.type()).isEqualTo(JobType.NIGHTLY_REVIEW);
    assertThat(world.outbox).isEmpty();
    assertThat(world.notifications).isEmpty();
  }
}
