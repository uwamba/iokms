package rw.ulk.iokms.knowledge.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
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
import rw.ulk.iokms.access.domain.AccessPolicy;
import rw.ulk.iokms.access.domain.Classification;
import rw.ulk.iokms.access.domain.Visibility;
import rw.ulk.iokms.knowledge.application.ItemDetail;
import rw.ulk.iokms.knowledge.application.ItemPage;
import rw.ulk.iokms.knowledge.application.ItemReader;
import rw.ulk.iokms.knowledge.application.ItemSummary;
import rw.ulk.iokms.knowledge.application.Paging;
import rw.ulk.iokms.knowledge.application.ReviewCommands;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.Forbidden;
import rw.ulk.iokms.taxonomy.domain.DepartmentId;

@WebMvcTest(ReviewController.class)
@Import(SecurityConfig.class)
class ReviewControllerTest {

  private static final UUID ID = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000002");

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private ReviewCommands reviews;
  @MockitoBean private ItemReader reader;

  private static ItemDetail detail(ItemStatus status) {
    return new ItemDetail(
        new ItemSummary(
            ID.toString(), "T", "t", "Runbook", status, "kc-alice", "Alice", Instant.EPOCH),
        4,
        AccessPolicy.of(Visibility.ORGANIZATION, Classification.INTERNAL, DepartmentId.newId()),
        Optional.empty(),
        Optional.empty());
  }

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "bob", "reader", "reviewer");
    TestTokens.register(decoder, "alice", "reader", "author");
  }

  @Test
  void approvingAnswersTheItemAsTheReviewerSeesIt() throws Exception {
    when(reviews.approve(any(), eq(new ItemId(ID)))).thenReturn(new ItemId(ID));
    when(reader.reviewed(any(), eq(new ItemId(ID)))).thenReturn(detail(ItemStatus.PUBLISHED));

    mvc.perform(as("bob", post("/api/items/" + ID + "/approve")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PUBLISHED"))
        .andExpect(jsonPath("$.revision").value(4));
  }

  @Test
  void rejectingPassesTheComment() throws Exception {
    when(reviews.sendBack(any(), eq(new ItemId(ID)), eq("Add the restore command")))
        .thenReturn(new ItemId(ID));
    when(reader.reviewed(any(), eq(new ItemId(ID)))).thenReturn(detail(ItemStatus.DRAFT));

    mvc.perform(
            as("bob", post("/api/items/" + ID + "/reject"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\": \"Add the restore command\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DRAFT"));
  }

  @Test
  void rejectingWithoutABodyMeansNoComment() throws Exception {
    when(reviews.sendBack(any(), eq(new ItemId(ID)), eq(""))).thenReturn(new ItemId(ID));
    when(reader.reviewed(any(), eq(new ItemId(ID)))).thenReturn(detail(ItemStatus.DRAFT));

    mvc.perform(as("bob", post("/api/items/" + ID + "/reject"))).andExpect(status().isOk());
    verify(reviews).sendBack(any(), eq(new ItemId(ID)), eq(""));
  }

  @Test
  void theQueueAnswersAPage() throws Exception {
    when(reader.awaitingReview(any(), eq(new Paging(0, 20))))
        .thenReturn(new ItemPage(List.of(detail(ItemStatus.IN_REVIEW).summary()), 1));

    mvc.perform(as("bob", get("/api/reviews")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].status").value("IN_REVIEW"));
  }

  @Test
  void aRefusalIs403InTheErrorFormat() throws Exception {
    when(reviews.approve(any(), any())).thenThrow(new Forbidden("Only reviewers can review items"));

    mvc.perform(as("alice", post("/api/items/" + ID + "/approve")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.message").value("Only reviewers can review items"));
  }
}
