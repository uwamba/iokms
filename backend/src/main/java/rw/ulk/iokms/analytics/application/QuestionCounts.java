package rw.ulk.iokms.analytics.application;

/**
 * What happened to the questions of a period.
 *
 * @param withSources questions that found at least one allowed passage
 * @param nothingFound questions that found none, so the model was not asked
 * @param failed answers that failed after their sources were found
 */
public record QuestionCounts(long withSources, long nothingFound, long failed) {}
