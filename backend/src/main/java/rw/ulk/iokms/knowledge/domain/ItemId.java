package rw.ulk.iokms.knowledge.domain;

import java.util.Objects;
import java.util.UUID;

/** Identifier of a knowledge item; a type of its own so it cannot be mixed up with other ids. */
public record ItemId(UUID value) {

  public ItemId {
    Objects.requireNonNull(value, "value");
  }

  public static ItemId newId() {
    return new ItemId(UUID.randomUUID());
  }
}
