/**
 * Trust module, domain layer: five factors combine into one trust score (spec D2 §5, D7 §3).
 *
 * <p>Pure Java with no clock: "today" is an input, so scores are repeatable in tests.
 */
package rw.ulk.iokms.trust.domain;
