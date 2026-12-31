package rw.ulk.iokms.knowledge.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.Instant;
import java.util.Optional;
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
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemDetail;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.application.UpkeepCommands;
import rw.ulk.iokms.knowledge.domain.IllegalTransition;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.knowledge.domain.LifecycleAction;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

@WebMvcTest(UpkeepController.class)
@Import(SecurityConfig.class)
class UpkeepControllerTest {

  private static final UUID ID = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000021");

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private UpkeepCommands upkeep;
  @MockitoBean private ItemReader reader;

  private static ItemDetail detail(ItemStatus status) {
    return new ItemDetail(
        new ItemSummary(
            ID.toString(), "T", "t", "Runbook", status, "kc-alice", "Alice", Instant.EPOCH),
        5,
        AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, DepartmentId.newId()),
        Optional.empty(),
        Optional.empty());
  }

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "alice", "reader", "author");
  }

  @Test
  void confirmingAnswersTheItemPublishedAgain() throws Exception {
    when(upkeep.confirm(any(), eq(new ItemId(ID)))).thenReturn(new ItemId(ID));
    when(reader.kept(any(), eq(new ItemId(ID)))).thenReturn(detail(ItemStatus.PUBLISHED));

    mvc.perform(as("alice", post("/api/items/" + ID + "/confirm")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PUBLISHED"))
        .andExpect(jsonPath("$.revision").value(5));
  }

  @Test
  void retiringAnswersTheArchivedItem() throws Exception {
    when(upkeep.retire(any(), eq(new ItemId(ID)))).thenReturn(new ItemId(ID));
    when(reader.kept(any(), eq(new ItemId(ID)))).thenReturn(detail(ItemStatus.ARCHIVED));

    mvc.perform(as("alice", post("/api/items/" + ID + "/retire")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("ARCHIVED"));
  }

  @Test
  void confirmingAnItemThatIsNotDueAnswers409() throws Exception {
    when(upkeep.confirm(any(), any()))
        .thenThrow(new IllegalTransition(ItemStatus.PUBLISHED, LifecycleAction.CONFIRM_VALID));

    mvc.perform(as("alice", post("/api/items/" + ID + "/confirm")))
        .andExpect(status().isConflict());
  }

  @Test
  void someoneElsesItemAnswers403AndAHiddenOne404() throws Exception {
    when(upkeep.retire(any(), eq(new ItemId(ID))))
        .thenThrow(new Forbidden("Only the owner or an admin can confirm or retire this item"));
    UUID hidden = UUID.randomUUID();
    when(upkeep.retire(any(), eq(new ItemId(hidden)))).thenThrow(new NotFound("Item " + hidden));

    mvc.perform(as("alice", post("/api/items/" + ID + "/retire")))
        .andExpect(status().isForbidden())
        .andExpect(
            jsonPath("$.message")
                .value("Only the owner or an admin can confirm or retire this item"));
    mvc.perform(as("alice", post("/api/items/" + hidden + "/retire")))
        .andExpect(status().isNotFound());
  }

  @Test
  void withoutATokenNothingChanges() throws Exception {
    mvc.perform(post("/api/items/" + ID + "/confirm")).andExpect(status().isUnauthorized());
    verify(upkeep, never()).confirm(any(), any());
  }
}
