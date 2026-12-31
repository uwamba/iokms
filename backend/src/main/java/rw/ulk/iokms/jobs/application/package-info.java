/**
 * Jobs module, application layer: the transactional outbox, its relay to the queue, and the worker
 * that runs each job with its handler (spec D5 §2).
 */
package rw.ulk.iokms.jobs.application;
