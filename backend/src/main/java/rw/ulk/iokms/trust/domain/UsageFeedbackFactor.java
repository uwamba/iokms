package rw.ulk.iokms.trust.domain;

/**
 * Usage feedback: helpful votes and citations against unhelpful votes.
 *
 * <p>(positive + 1) / (positive + negative + 2): neutral 0.5 with no votes, and a few votes cannot
 * swing it to 0 or 1. Every {@value #CITATIONS_PER_VOTE} citations count as one helpful vote.
 */
final class UsageFeedbackFactor implements TrustFactor {

  static final double CITATIONS_PER_VOTE = 10.0;

  @Override
  public FactorKind kind() {
    return FactorKind.USAGE_FEEDBACK;
  }

  @Override
  public FactorResult evaluate(TrustInputs inputs) {
    TrustInputs.Feedback feedback = inputs.feedback();
    double positive = feedback.helpfulVotes() + feedback.citations() / CITATIONS_PER_VOTE;
    double score = (positive + 1) / (positive + feedback.unhelpfulVotes() + 2);
    String explanation =
        feedback.helpfulVotes()
            + " helpful, "
            + feedback.unhelpfulVotes()
            + " unhelpful votes; cited "
            + feedback.citations()
            + " times";
    return new FactorResult(kind(), score, explanation);
  }
}
