package rw.ulk.iokms.taxonomy.domain;

/** The kinds of value a department-defined field can hold (spec D2 §3). */
public enum FieldType {
  TEXT,
  NUMBER,
  DATE,
  CHOICE,
  PERSON,
  LINK,
  FILE
}
