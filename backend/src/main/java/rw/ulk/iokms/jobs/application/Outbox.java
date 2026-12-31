package rw.ulk.iokms.jobs.application;

import rw.ulk.iokms.jobs.domain.Job;

/**
 * Where a use case leaves a job (spec D5 §2). The job is stored in the caller's transaction, beside
 * the change it follows: either both are saved or neither is. Nothing is sent to the queue here.
 */
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface Outbox {

  /**
   * Stores the job for the relay.
   *
   * @throws org.springframework.transaction.IllegalTransactionStateException outside a transaction
   */
  void add(Job job);
}
