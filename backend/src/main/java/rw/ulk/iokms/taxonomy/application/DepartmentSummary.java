package rw.ulk.iokms.taxonomy.application;

import java.util.UUID;

/** A department as the administration list shows it. */
public record DepartmentSummary(UUID id, String name, int typeCount) {}
