package rw.ulk.iokms.access.domain;

/** Who an item is meant for, before the clearance check. */
public enum Visibility {
  /** Everyone signed in. */
  ORGANIZATION,
  /** Only the item's own department. */
  DEPARTMENT,
  /** The item's own department and the policy's allowed groups. */
  GROUPS
}
