package rw.ulk.iokms.taxonomy.domain;

import java.util.Objects;
import java.util.UUID;

/** Identifier of a knowledge type. */
public record KnowledgeTypeId(UUID value) {

  public KnowledgeTypeId {
    Objects.requireNonNull(value, "value");
  }

  public static KnowledgeTypeId newId() {
    return new KnowledgeTypeId(UUID.randomUUID());
  }
}
