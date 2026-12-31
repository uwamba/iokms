package rw.ulk.iokms.retrieval.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.ingestion.application.Embedder;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

class RetrieverChainTest {

  private static final SignedInUser ALICE =
      new SignedInUser(new UserId("kc-alice"), "alice", "Alice", Set.of("reader"), Set.of());
  private static final Viewer ALICE_VIEW =
      new Viewer(
          ALICE.id(), Optional.of(DepartmentId.newId()), Set.of("it"), Classification.INTERNAL);

  /** Returns the passages it was given and remembers who asked and how many. */
  private static final class FakeIndex implements PassageIndex {
    List<Passage> byVector = List.of();
    List<Passage> byKeyword = List.of();
    final List<Viewer> viewers = new ArrayList<>();
    final List<Integer> limits = new ArrayList<>();

    @Override
    public List<Passage> nearest(Vector question, Viewer viewer, int limit) {
      viewers.add(viewer);
      limits.add(limit);
      return byVector.stream().limit(limit).toList();
    }

    @Override
    public List<Passage> matching(String question, Viewer viewer, int limit) {
      viewers.add(viewer);
      limits.add(limit);
      return byKeyword.stream().limit(limit).toList();
    }
  }

  private static final class FakeEmbedder implements Embedder {
    int vectors = 1;

    @Override
    public String model() {
      return "fake";
    }

    @Override
    public List<Vector> embed(List<String> texts) {
      List<Vector> out = new ArrayList<>();
      for (int i = 0; i < vectors; i++) {
        out.add(new Vector(new float[] {1, 0}));
      }
      return out;
    }
  }

  private final FakeIndex index = new FakeIndex();
  private final FakeEmbedder embedder = new FakeEmbedder();
  private final CurrentUserService users = mock(CurrentUserService.class);
  private final AuditRecorder audit = mock(AuditRecorder.class);
  private final Retriever chain =
      new RetrieverChain().retriever(embedder, index, new RetrievalSettings(20, 6), users, audit);

  private static Passage passage(String text, double trust) {
    return new Passage(
        UUID.randomUUID(),
        new ItemId(UUID.randomUUID()),
        "Item " + text,
        1,
        text,
        OptionalDouble.of(trust),
        0,
        0);
  }

  @Test
  void theChainFiltersByTheAskersCurrentAccessRanksByTrustAndAuditsTheQuestion() {
    when(users.viewer(ALICE)).thenReturn(ALICE_VIEW);
    Passage relevantButStale = passage("stale", 0.1);
    Passage trusted = passage("trusted", 0.9);
    index.byVector = List.of(relevantButStale, trusted);
    index.byKeyword = List.of(relevantButStale, trusted);

    List<Passage> found = chain.retrieve(RetrievalQuery.of("How to restore?", ALICE, 6));

    assertThat(found).extracting(Passage::text).containsExactly("trusted", "stale");
    assertThat(index.viewers).containsOnly(ALICE_VIEW);
    assertThat(index.limits).containsOnly(20);
    verify(audit)
        .record(
            eq(ALICE.id()),
            eq("QUESTION_ASKED"),
            startsWith("question: How to restore? | items: " + trusted.item().value()));
  }

  @Test
  void aSearchWithoutTheAccessFilterIsRefused() {
    HybridRetriever hybrid = new HybridRetriever(embedder, index);

    assertThatThrownBy(() -> hybrid.retrieve(RetrievalQuery.of("q", ALICE, 6)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("a query must be authorized first");
    assertThat(index.viewers).isEmpty();
  }

  @Test
  void theHybridSearchReturnsAtMostTheLimit() {
    index.byVector = List.of(passage("a", 1), passage("b", 1), passage("c", 1));
    HybridRetriever hybrid = new HybridRetriever(embedder, index);

    assertThat(hybrid.retrieve(RetrievalQuery.of("q", ALICE, 2).authorizedFor(ALICE_VIEW)))
        .hasSize(2);
  }

  @Test
  void aModelGivingTheWrongNumberOfVectorsIsAnError() {
    embedder.vectors = 2;
    HybridRetriever hybrid = new HybridRetriever(embedder, index);

    assertThatThrownBy(
            () -> hybrid.retrieve(RetrievalQuery.of("q", ALICE, 2).authorizedFor(ALICE_VIEW)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void aLargerLimitThanTheCandidatesIsStillHonoured() {
    Retriever next =
        query -> {
          assertThat(query.limit()).isEqualTo(30);
          return List.of();
        };

    assertThat(new TrustAwareRetriever(next, 20).retrieve(RetrievalQuery.of("q", ALICE, 30)))
        .isEmpty();
  }

  @Test
  void theAuditKeepsAShortSingleLineQuestionAndEachItemOnce() {
    Passage first = passage("a", 1);
    Passage sameItem =
        new Passage(UUID.randomUUID(), first.item(), "x", 1, "b", OptionalDouble.empty(), 0, 0);

    String subject =
        AuditedRetriever.subject("  How\n   to " + "x".repeat(300), List.of(first, sameItem));

    assertThat(subject)
        .startsWith("question: How to xxx")
        .endsWith(" | items: " + first.item().value());
    assertThat(subject.substring("question: ".length(), subject.indexOf(" | ")))
        .hasSize(AuditedRetriever.MAX_QUESTION);
  }

  @Test
  void aQueryNeedsAPositiveLimitAndTheSettingsAreChecked() {
    assertThatThrownBy(() -> RetrievalQuery.of("q", ALICE, 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RetrievalSettings(5, 6))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RetrievalSettings(5, 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(new RetrievalSettings(6, 6).passages()).isEqualTo(6);
  }
}
