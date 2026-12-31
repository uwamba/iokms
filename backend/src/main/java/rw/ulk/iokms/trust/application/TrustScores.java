package rw.ulk.iokms.trust.application;

import java.util.List;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** The stored trust score of each item, which retrieval reads for ranking (spec D7 §3). */
public interface TrustScores {

  void save(ItemId item, double score);

  /** Published items that have no score yet. */
  List<ItemId> unscoredPublished();
}
