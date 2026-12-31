package rw.ulk.iokms.retrieval.application;

import java.util.List;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.retrieval.domain.Passage;

/**
 * Adds the asker's access filter to the query (spec D2 §4: identify, then filter). It always uses
 * the asker's current department, groups and clearance, never a filter given by the caller.
 */
public final class AuthorizedRetriever implements Retriever {

  private final Retriever next;
  private final CurrentUserService users;

  public AuthorizedRetriever(Retriever next, CurrentUserService users) {
    this.next = next;
    this.users = users;
  }

  @Override
  public List<Passage> retrieve(RetrievalQuery query) {
    return next.retrieve(query.authorizedFor(users.viewer(query.asker())));
  }
}
