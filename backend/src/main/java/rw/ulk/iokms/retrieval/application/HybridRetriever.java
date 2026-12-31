package rw.ulk.iokms.retrieval.application;

import java.util.List;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.ingestion.application.Embedder;
import rw.ulk.iokms.ingestion.domain.Vector;
import rw.ulk.iokms.retrieval.domain.Passage;
import rw.ulk.iokms.retrieval.domain.RankFusion;

/**
 * Vector search plus keyword search, merged by rank (spec D3 §2, D5 §3). It refuses a query that
 * did not pass {@link AuthorizedRetriever}: without a viewer there is no access filter, and a
 * search without one must never run.
 */
public final class HybridRetriever implements Retriever {

  private static final int ONE_QUESTION = 1;

  private final Embedder embedder;
  private final PassageIndex index;

  public HybridRetriever(Embedder embedder, PassageIndex index) {
    this.embedder = embedder;
    this.index = index;
  }

  @Override
  public List<Passage> retrieve(RetrievalQuery query) {
    Viewer viewer =
        query
            .viewer()
            .orElseThrow(() -> new IllegalStateException("a query must be authorized first"));
    List<Vector> vectors = embedder.embed(List.of(query.text()));
    if (vectors.size() != ONE_QUESTION) {
      throw new IllegalStateException("the model gave " + vectors.size() + " vectors for 1 text");
    }
    List<Passage> merged =
        RankFusion.merge(
            index.nearest(vectors.get(0), viewer, query.limit()),
            index.matching(query.text(), viewer, query.limit()));
    return merged.stream().limit(query.limit()).toList();
  }
}
