package rw.ulk.iokms.knowledge.application;

import java.util.Map;
import java.util.Set;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/**
 * What an author types into the item editor, before it is checked.
 *
 * @param content may be null, read as empty text
 * @param fieldValues may be null, read as no values
 * @param policy may be null, reported as a missing field
 */
public record ItemInput(
    String title, String content, Map<String, String> fieldValues, PolicyInput policy) {

  public ItemInput {
    content = content == null ? "" : content;
    fieldValues = fieldValues == null ? Map.of() : Map.copyOf(fieldValues);
  }

  /** Who may see the item and how sensitive it is. */
  public record PolicyInput(
      Visibility visibility, Classification classification, Set<String> allowedGroups) {

    public PolicyInput {
      allowedGroups = allowedGroups == null ? Set.of() : Set.copyOf(allowedGroups);
    }

    /**
     * @throws IllegalArgumentException when the combination is not allowed
     * @throws NullPointerException when visibility or classification is missing
     */
    AccessPolicy toPolicy(DepartmentId ownerDepartment) {
      return new AccessPolicy(visibility, classification, ownerDepartment, allowedGroups);
    }
  }
}
