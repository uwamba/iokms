package rw.ulk.iokms.retrieval.application;

import java.util.Objects;
import java.util.Optional;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.Viewer;

/**
 * A question on its way through the retriever chain.
 *
 * @param viewer the access filter; empty until {@link AuthorizedRetriever} has added it, and a
 *     search refuses to run without it
 * @param limit how many passages to return
 */
public record RetrievalQuery(String text, SignedInUser asker, Optional<Viewer> viewer, int limit) {

  public RetrievalQuery {
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(asker, "asker");
    Objects.requireNonNull(viewer, "viewer");
    if (limit <= 0) {
      throw new IllegalArgumentException("limit must be positive: " + limit);
    }
  }

  /** A question not yet authorized. */
  public static RetrievalQuery of(String text, SignedInUser asker, int limit) {
    return new RetrievalQuery(text, asker, Optional.empty(), limit);
  }

  public RetrievalQuery authorizedFor(Viewer filter) {
    return new RetrievalQuery(text, asker, Optional.of(filter), limit);
  }

  public RetrievalQuery withLimit(int newLimit) {
    return new RetrievalQuery(text, asker, viewer, newLimit);
  }
}
