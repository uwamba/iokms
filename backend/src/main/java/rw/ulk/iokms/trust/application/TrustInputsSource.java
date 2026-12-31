package rw.ulk.iokms.trust.application;

import java.util.Optional;
import rw.ulk.iokms.knowledge.domain.ItemId;

/** Reads the facts the trust factors need. */
// A port with one method today; it is not meant as a lambda target
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface TrustInputsSource {

  /** Empty if the item does not exist. */
  Optional<TrustFacts> facts(ItemId item);
}
