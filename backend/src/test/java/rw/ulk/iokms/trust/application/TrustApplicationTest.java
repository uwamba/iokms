package rw.ulk.iokms.trust.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.trust.domain.FactorKind;
import rw.ulk.iokms.trust.domain.FactorResult;
import rw.ulk.iokms.trust.domain.TrustBadge;
import rw.ulk.iokms.trust.domain.TrustInputs;
import rw.ulk.iokms.trust.domain.TrustScore;
import rw.ulk.iokms.trust.domain.TrustWeights;

class TrustApplicationTest {

  /** 30 Dec 2026, 23:30 in Kigali (UTC+2), which is still 21:30 UTC. */
  private static final Clock KIGALI =
      Clock.fixed(Instant.parse("2026-12-30T21:30:00Z"), ZoneId.of("Africa/Kigali"));

  private static final TrustSettings DEFAULTS = new TrustSettings(0.30, 0.25, 0.15, 0.15, 0.15);

  /** Facts and scores by item, in memory. */
  private static final class FakeStore implements TrustInputsSource, TrustScores {
    final Map<ItemId, TrustFacts> facts = new HashMap<>();
    final Map<ItemId, Double> saved = new HashMap<>();

    @Override
    public Optional<TrustFacts> facts(ItemId item) {
      return Optional.ofNullable(facts.get(item));
    }

    @Override
    public void save(ItemId item, double score) {
      saved.put(item, score);
    }

    @Override
    public List<ItemId> unscoredPublished() {
      return facts.keySet().stream()
          .filter(item -> !saved.containsKey(item))
          .sorted((a, b) -> a.value().compareTo(b.value()))
          .toList();
    }
  }

  private final FakeStore store = new FakeStore();
  private final TrustAssessor assessor = new TrustAssessor(store, KIGALI, DEFAULTS);
  private final ItemId item = new ItemId(UUID.randomUUID());

  /** Published yesterday by an approver of the department, with every required field. */
  private static TrustFacts trusted() {
    return new TrustFacts(
        ItemStatus.PUBLISHED,
        90,
        Optional.of(Instant.parse("2026-12-29T10:00:00Z")),
        true,
        true,
        3,
        3);
  }

  private static double factor(TrustScore score, FactorKind kind) {
    return score.factors().stream()
        .filter(f -> f.kind() == kind)
        .mapToDouble(FactorResult::score)
        .findFirst()
        .orElseThrow();
  }

  @Test
  void aFreshVerifiedCompleteItemScoresHighWithEveryFactorExplained() {
    store.facts.put(item, trusted());

    TrustScore score = assessor.assess(item).orElseThrow();

    assertThat(score.factors())
        .hasSize(5)
        .allSatisfy(f -> assertThat(f.explanation()).isNotBlank());
    assertThat(factor(score, FactorKind.FRESHNESS)).isEqualTo(1.0);
    assertThat(factor(score, FactorKind.VERIFICATION)).isEqualTo(1.0);
    assertThat(factor(score, FactorKind.SOURCE_AUTHORITY)).isEqualTo(1.0);
    assertThat(factor(score, FactorKind.USAGE_FEEDBACK)).isEqualTo(0.5);
    assertThat(factor(score, FactorKind.COMPLETENESS)).isEqualTo(1.0);
    // 0.30 + 0.25 + 0.15 + 0.15 x 0.5 + 0.15 = 0.925
    assertThat(score.value()).isCloseTo(0.925, org.assertj.core.data.Offset.offset(1e-9));
    assertThat(score.badge()).isEqualTo(TrustBadge.HIGH);
  }

  @Test
  void theDayIsTakenInTheServersZoneNotInUtc() {
    TrustFacts facts =
        new TrustFacts(
            ItemStatus.PUBLISHED,
            90,
            Optional.of(Instant.parse("2026-12-30T22:30:00Z")),
            false,
            false,
            0,
            0);

    TrustInputs inputs = TrustAssessor.inputs(facts, LocalDate.now(KIGALI), KIGALI);

    assertThat(inputs.today()).isEqualTo(LocalDate.of(2026, 12, 30));
    assertThat(inputs.review().lastConfirmedOn()).contains(LocalDate.of(2026, 12, 31));
    assertThat(inputs.feedback()).isEqualTo(TrustAssessor.NO_FEEDBACK);
    assertThat(inputs.completeness()).isEqualTo(new TrustInputs.Completeness(0, 0));
    assertThat(inputs.source()).isEqualTo(new TrustInputs.Source(false, false));
  }

  @Test
  void aNeverConfirmedDraftScoresLow() {
    store.facts.put(
        item, new TrustFacts(ItemStatus.DRAFT, 90, Optional.empty(), false, false, 0, 2));

    TrustScore score = assessor.assess(item).orElseThrow();

    assertThat(score.badge()).isEqualTo(TrustBadge.LOW);
    assertThat(factor(score, FactorKind.FRESHNESS)).isZero();
  }

  @Test
  void anUnknownItemHasNoScore() {
    assertThat(assessor.assess(item)).isEmpty();
  }

  @Test
  void theWeightsComeFromTheSettings() {
    assertThat(DEFAULTS.weights()).isEqualTo(TrustWeights.defaults());
    store.facts.put(item, trusted());
    TrustAssessor onlyFeedback = new TrustAssessor(store, KIGALI, new TrustSettings(0, 0, 0, 1, 0));

    assertThat(onlyFeedback.assess(item).orElseThrow().value()).isEqualTo(0.5);
  }

  @Test
  void theRefreshJobStoresTheScoreAndIgnoresAMissingItem() {
    store.facts.put(item, trusted());
    TrustRefreshHandler handler = new TrustRefreshHandler(assessor, store);

    handler.handle(Job.of(JobType.TRUST_REFRESH, item.value(), Map.of()));
    handler.handle(Job.of(JobType.TRUST_REFRESH, UUID.randomUUID(), Map.of()));

    assertThat(handler.type()).isEqualTo(JobType.TRUST_REFRESH);
    assertThat(store.saved).containsOnlyKeys(item);
    assertThat(store.saved.get(item)).isCloseTo(0.925, org.assertj.core.data.Offset.offset(1e-9));
  }

  @Test
  void theBackfillQueuesOnlyItemsWithoutAScore() {
    ItemId scored = new ItemId(UUID.randomUUID());
    store.facts.put(item, trusted());
    store.facts.put(scored, trusted());
    store.saved.put(scored, 0.9);
    List<Job> outbox = new ArrayList<>();

    int queued = new TrustBackfill(store, outbox::add).queueMissing();

    assertThat(queued).isOne();
    assertThat(outbox)
        .singleElement()
        .satisfies(job -> {
          assertThat(job.type()).isEqualTo(JobType.TRUST_REFRESH);
          assertThat(job.subjectId()).isEqualTo(item.value());
        });
  }
}
