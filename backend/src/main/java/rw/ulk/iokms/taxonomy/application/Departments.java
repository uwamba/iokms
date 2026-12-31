package rw.ulk.iokms.taxonomy.application;

import java.util.List;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

/** The organization's departments; administrators set them up, types belong to one each. */
public interface Departments {

  /** Every department, sorted by name, with how many types it has. */
  List<DepartmentSummary> all();

  boolean exists(DepartmentId id);
}
