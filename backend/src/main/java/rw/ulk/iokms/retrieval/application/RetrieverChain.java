package rw.ulk.iokms.retrieval.application;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.audit.application.AuditRecorder;
import rw.ulk.iokms.ingestion.application.Embedder;

/**
 * Builds the chain of spec D3 §2, outermost first: Audited, Authorized, TrustAware, Hybrid. Only
 * the whole chain is a bean, so no caller can reach a search without the access filter.
 */
@Configuration
class RetrieverChain {

  @Bean
  Retriever retriever(
      Embedder embedder,
      PassageIndex index,
      RetrievalSettings settings,
      CurrentUserService users,
      AuditRecorder audit) {
    Retriever hybrid = new HybridRetriever(embedder, index);
    Retriever ranked = new TrustAwareRetriever(hybrid, settings.candidates());
    return new AuditedRetriever(new AuthorizedRetriever(ranked, users), audit);
  }
}
