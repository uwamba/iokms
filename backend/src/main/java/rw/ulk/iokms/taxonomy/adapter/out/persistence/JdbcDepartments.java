package rw.ulk.iokms.taxonomy.adapter.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import rw.ulk.iokms.taxonomy.application.DepartmentSummary;
import rw.ulk.iokms.taxonomy.application.Departments;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

@Component
class JdbcDepartments implements Departments {

  private static final String ALL =
      """
      SELECT d.id, d.name, count(t.id) AS type_count
      FROM department d LEFT JOIN knowledge_type t ON t.department_id = d.id
      GROUP BY d.id, d.name
      ORDER BY d.name, d.id
      """;

  private static final String EXISTS = "SELECT EXISTS (SELECT 1 FROM department WHERE id = :id)";

  private final NamedParameterJdbcTemplate jdbc;

  JdbcDepartments(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<DepartmentSummary> all() {
    return jdbc.query(
        ALL,
        new MapSqlParameterSource(),
        (row, n) ->
            new DepartmentSummary(
                row.getObject("id", UUID.class), row.getString("name"), row.getInt("type_count")));
  }

  @Override
  public boolean exists(DepartmentId id) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(EXISTS, new MapSqlParameterSource("id", id.value()), Boolean.class));
  }
}
