package rw.ulk.iokms.taxonomy.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import rw.ulk.iokms.TestTokens;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.taxonomy.application.DepartmentSummary;
import rw.ulk.iokms.taxonomy.application.TypeAdmin;
import rw.ulk.iokms.taxonomy.application.TypeCatalog;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

@WebMvcTest(AdminTypeController.class)
@Import(SecurityConfig.class)
class AdminTypeControllerTest {

  private static final UUID DEPT = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000041");
  private static final UUID TYPE = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000042");
  private static final String BODY =
      """
      {"name":"Disaster recovery","reviewCycleDays":180,
       "fields":[{"key":"tier","label":"Tier","type":"CHOICE","required":true,"choices":["Gold"]}]}
      """;
  private static final KnowledgeType SAVED =
      new KnowledgeType(
          new KnowledgeTypeId(TYPE),
          new DepartmentId(DEPT),
          "Disaster recovery",
          180,
          List.of(FieldDefinition.choice("tier", "Tier", true, List.of("Gold"))));

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private TypeAdmin admin;
  @MockitoBean private TypeCatalog catalog;
  @MockitoBean private CurrentUserService users;

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "gina", "reader", "admin");
    TestTokens.register(decoder, "alice", "reader", "author");
  }

  @Test
  void theDepartmentsAreListedWithTheirTypeCounts() throws Exception {
    when(admin.departments(any())).thenReturn(List.of(new DepartmentSummary(DEPT, "IT", 2)));

    mvc.perform(as("gina", get("/api/departments")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(DEPT.toString()))
        .andExpect(jsonPath("$[0].name").value("IT"))
        .andExpect(jsonPath("$[0].typeCount").value(2));
  }

  @Test
  void creatingATypeAnswers201WithItsLocationAndShape() throws Exception {
    when(admin.create(
            argThat(u -> u.username().equals("gina")),
            eq(new DepartmentId(DEPT)),
            argThat(input ->
                input.name().equals("Disaster recovery")
                    && input.reviewCycleDays() == 180
                    && input.fields().get(0).type().equals("CHOICE")
                    && input.fields().get(0).isRequired()
                    && input.fields().get(0).choices().equals(List.of("Gold")))))
        .thenReturn(SAVED);

    mvc.perform(
            as("gina", post("/api/departments/" + DEPT + "/types"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/types/" + TYPE))
        .andExpect(jsonPath("$.id").value(TYPE.toString()))
        .andExpect(jsonPath("$.departmentId").value(DEPT.toString()))
        .andExpect(jsonPath("$.reviewCycleDays").value(180))
        .andExpect(jsonPath("$.fields[0].key").value("tier"))
        .andExpect(jsonPath("$.fields[0].type").value("CHOICE"))
        .andExpect(jsonPath("$.fields[0].choices[0]").value("Gold"));
  }

  @Test
  void updatingATypeAnswersIt() throws Exception {
    when(admin.update(any(), eq(new KnowledgeTypeId(TYPE)), any())).thenReturn(SAVED);

    mvc.perform(
            as("gina", put("/api/types/" + TYPE))
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Disaster recovery"));
  }

  @Test
  void problemsAnswer422WithTheirPaths() throws Exception {
    when(admin.update(any(), any(), any()))
        .thenThrow(
            new InvalidFieldValues(
                List.of(new FieldError("fields[0].key", "cannot change once items may use it"))));

    mvc.perform(
            as("gina", put("/api/types/" + TYPE))
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("fields[0].key"))
        .andExpect(jsonPath("$.details[0].reason").value("cannot change once items may use it"));
  }

  @Test
  void aNonAdminAnswers403AndNoTokenAnswers401() throws Exception {
    when(admin.departments(argThat(u -> u.username().equals("alice"))))
        .thenThrow(new Forbidden("Only administrators can do this"));

    mvc.perform(as("alice", get("/api/departments"))).andExpect(status().isForbidden());
    mvc.perform(get("/api/departments")).andExpect(status().isUnauthorized());
  }
}
