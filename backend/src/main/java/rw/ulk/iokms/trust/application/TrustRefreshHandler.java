package rw.ulk.iokms.trust.application;

import org.springframework.stereotype.Component;
import rw.ulk.iokms.jobs.application.JobHandler;
import rw.ulk.iokms.jobs.domain.Job;
import rw.ulk.iokms.jobs.domain.JobType;
import rw.ulk.iokms.knowledge.domain.ItemId;

/**
 * Computes and stores an item's trust score (spec D7 §3: on events, and nightly from Step 16). It
 * reads the item when it runs, so running it twice gives the same score.
 */
@Component
public class TrustRefreshHandler implements JobHandler {

  private final TrustAssessor assessor;
  private final TrustScores scores;

  public TrustRefreshHandler(TrustAssessor assessor, TrustScores scores) {
    this.assessor = assessor;
    this.scores = scores;
  }

  @Override
  public JobType type() {
    return JobType.TRUST_REFRESH;
  }

  @Override
  public void handle(Job job) {
    ItemId item = new ItemId(job.subjectId());
    assessor.assess(item).ifPresent(score -> scores.save(item, score.value()));
  }
}
