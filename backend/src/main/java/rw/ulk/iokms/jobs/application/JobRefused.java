package rw.ulk.iokms.jobs.application;

/**
 * Thrown by a handler when a job can never succeed, for example a document over the size limit. The
 * worker moves the job to the dead-letter list at once instead of retrying it.
 */
public class JobRefused extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public JobRefused(String reason) {
    super(reason);
  }

  /**
   * @param reason plain words for the user
   * @param cause what made the job impossible, kept for the log
   */
  public JobRefused(String reason, Throwable cause) {
    super(reason, cause);
  }
}
