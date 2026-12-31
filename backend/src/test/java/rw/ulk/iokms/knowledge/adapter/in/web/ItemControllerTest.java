package rw.ulk.iokms.knowledge.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemCommands;
import rw.ulk.iokms.knowledge.application.ItemDetail;
import rw.ulk.iokms.knowledge.application.ItemInput;
import rw.ulk.iokms.knowledge.application.ItemPage;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.KnowledgeVersion;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;
import rw.ulk.iokms.taxonomy.domain.KnowledgeTypeId;

/** {@code /api/items} answers the shapes of {@code docs/api-contract.md}. */
@WebMvcTest(ItemController.class)
@Import(SecurityConfig.class)
class ItemControllerTest {

  private static final UUID ID = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000001");
  private static final UUID TYPE = UUID.fromString("3f2a0c3e-0000-4000-8000-0000000000aa");

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private ItemReader reader;
  @MockitoBean private ItemCommands commands;

  private static final ItemSummary SUMMARY =
      new ItemSummary(
          ID.toString(),
          "Core database recovery",
          TYPE.toString(),
          "Runbook",
          ItemStatus.DRAFT,
          "kc-alice",
          "Alice Uwase",
          Instant.parse("2026-12-30T08:00:00Z"));

  private static final ItemDetail DETAIL =
      new ItemDetail(
          SUMMARY,
          3,
          AccessPolicy.forGroups(
              Classification.CONFIDENTIAL, DepartmentId.newId(), Set.of("b", "a")),
          Optional.of(KnowledgeVersion.of(1, "Restore", Map.of("hours", "4"))),
          Optional.empty());

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "alice", "reader", "author");
    when(reader.get(any(SignedInUser.class), eq(new ItemId(ID)))).thenReturn(DETAIL);
  }

  @Test
  void theItemPageHasTheAgreedShape() throws Exception {
    mvc.perform(as("alice", get("/api/items/" + ID)))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {"id": "%s", "title": "Core database recovery", "typeId": "%s",
                     "typeName": "Runbook", "status": "DRAFT", "ownerId": "kc-alice",
                     "ownerName": "Alice Uwase", "updatedAt": "2026-12-30T08:00:00Z",
                     "revision": 3,
                     "policy": {"visibility": "GROUPS", "classification": "CONFIDENTIAL",
                                "allowedGroups": ["a", "b"]},
                     "published": {"number": 1, "content": "Restore",
                                   "fieldValues": {"hours": "4"}},
                     "draft": null}
                    """
                        .formatted(ID, TYPE),
                    true));
  }

  @Test
  void theListPassesFilterAndPagingAndAnswersItemsAndTotal() throws Exception {
    when(reader.list(any(), eq(Optional.of(ItemStatus.PUBLISHED)), eq(new Paging(2, 5))))
        .thenReturn(new ItemPage(List.of(SUMMARY), 11));

    mvc.perform(as("alice", get("/api/items?status=PUBLISHED&page=2&size=5")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(11))
        .andExpect(jsonPath("$.items[0].typeName").value("Runbook"))
        .andExpect(jsonPath("$.items[0].ownerName").value("Alice Uwase"));
  }

  @Test
  void theListDefaultsToTheFirstPageOfTwenty() throws Exception {
    when(reader.list(any(), eq(Optional.empty()), eq(new Paging(0, 20))))
        .thenReturn(new ItemPage(List.of(), 0));

    mvc.perform(as("alice", get("/api/items")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(0));
  }

  @Test
  void creatingAnswers201WithTheNewItemAndItsAddress() throws Exception {
    when(commands.create(any(), eq(new KnowledgeTypeId(TYPE)), any())).thenReturn(new ItemId(ID));

    mvc.perform(
            as("alice", post("/api/items"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"typeId": "%s", "title": "Core database recovery", "content": "Restore",
                     "fieldValues": {"hours": "4"},
                     "policy": {"visibility": "ORGANIZATION", "classification": "INTERNAL"}}
                    """
                        .formatted(TYPE)))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/items/" + ID))
        .andExpect(jsonPath("$.id").value(ID.toString()));
    verify(commands)
        .create(
            any(),
            eq(new KnowledgeTypeId(TYPE)),
            eq(
                new ItemInput(
                    "Core database recovery",
                    "Restore",
                    Map.of("hours", "4"),
                    new ItemInput.PolicyInput(
                        Visibility.ORGANIZATION, Classification.INTERNAL, null))));
  }

  @Test
  void creatingWithoutATypeIs422() throws Exception {
    mvc.perform(
            as("alice", post("/api/items"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"T\"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("typeId"))
        .andExpect(jsonPath("$.details[0].reason").value("is required"));
    verifyNoInteractions(commands);
  }

  @Test
  void updatingSendsTheRevisionTheUserRead() throws Exception {
    when(commands.update(any(), eq(new ItemId(ID)), any(), eq(3L))).thenReturn(new ItemId(ID));

    mvc.perform(
            as("alice", put("/api/items/" + ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"title": "T", "content": "C", "fieldValues": {},
                     "policy": {"visibility": "ORGANIZATION", "classification": "INTERNAL"},
                     "revision": 3}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.revision").value(3));
  }

  @Test
  void updatingWithoutARevisionIs422() throws Exception {
    mvc.perform(
            as("alice", put("/api/items/" + ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": \"T\"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("revision"));
  }

  @Test
  void submittingAnswersTheItem() throws Exception {
    when(commands.submit(any(), eq(new ItemId(ID)))).thenReturn(new ItemId(ID));

    mvc.perform(as("alice", post("/api/items/" + ID + "/submit")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(ID.toString()));
  }

  @Test
  void aMalformedIdOrStatusIs422() throws Exception {
    mvc.perform(as("alice", get("/api/items/not-a-uuid")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PARAMETER_INVALID"))
        .andExpect(jsonPath("$.details[0].field").value("id"));
    mvc.perform(as("alice", get("/api/items?status=LOST")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("status"));
  }

  @Test
  void needsAToken() throws Exception {
    mvc.perform(get("/api/items")).andExpect(status().isUnauthorized());
  }
}
