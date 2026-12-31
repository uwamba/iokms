/**
 * Access module, domain layer: who may see which knowledge (spec D2 §4).
 *
 * <p>Deny by default. Roles (what a person may do) are checked in use cases; this package decides
 * only what a person may see. Pure Java: no framework classes.
 */
package rw.ulk.iokms.access.domain;
