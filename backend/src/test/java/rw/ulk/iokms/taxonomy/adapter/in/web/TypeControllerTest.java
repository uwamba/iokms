package rw.ulk.iokms.taxonomy.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import rw.ulk.iokms.TestTokens;
import rw.ulk.iokms.access.application.CurrentUserService;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Viewer;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.UserId;
import rw.ulk.iokms.taxonomy.application.TypeCatalog;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.FieldDefinition;
import rw.ulk.iokms.taxonomy.domain.FieldType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeType;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** {@code GET /api/types} answers the shape of {@code docs/api-contract.md}. */
@WebMvcTest(TypeController.class)
@Import(SecurityConfig.class)
class TypeControllerTest {

  private static final DepartmentId IT =
      new DepartmentId(UUID.fromString("00000000-0000-4000-8000-0000000000d1"));
  private static final KnowledgeTypeId TYPE =
      new KnowledgeTypeId(UUID.fromString("00000000-0000-4000-8000-0000000000aa"));

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private TypeCatalog catalog;
  @MockitoBean private CurrentUserService users;

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "alice", "reader", "author");
    TestTokens.register(decoder, "root", "admin");
    when(users.viewer(any()))
        .thenReturn(
            new Viewer(new UserId("kc-alice"), Optional.of(IT), Set.of(), Classification.INTERNAL));
  }

  @Test
  void answersTheTypesOfTheUsersDepartmentInTheAgreedShape() throws Exception {
    when(catalog.usableBy(Optional.of(IT), false))
        .thenReturn(
            List.of(
                new KnowledgeType(
                    TYPE,
                    IT,
                    "Disaster recovery",
                    180,
                    List.of(
                        FieldDefinition.of(
                            "recovery_time_hours", "Recovery time (hours)", FieldType.NUMBER, true),
                        FieldDefinition.choice("tier", "Tier", false, List.of("Gold"))))));

    mvc.perform(as("alice", get("/api/types")))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    [{"id": "00000000-0000-4000-8000-0000000000aa",
                      "departmentId": "00000000-0000-4000-8000-0000000000d1",
                      "name": "Disaster recovery", "reviewCycleDays": 180,
                      "fields": [
                        {"key": "recovery_time_hours", "label": "Recovery time (hours)",
                         "type": "NUMBER", "required": true, "choices": []},
                        {"key": "tier", "label": "Tier", "type": "CHOICE", "required": false,
                         "choices": ["Gold"]}]}]
                    """,
                    true));
  }

  @Test
  void anAdministratorIsAskedForEveryType() throws Exception {
    when(catalog.usableBy(any(), eq(true))).thenReturn(List.of());

    mvc.perform(as("root", get("/api/types")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());
  }
}
