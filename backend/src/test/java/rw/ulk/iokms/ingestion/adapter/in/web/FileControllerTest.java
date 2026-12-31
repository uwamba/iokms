package rw.ulk.iokms.ingestion.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import rw.ulk.iokms.TestTokens;
import rw.ulk.iokms.ingestion.application.FileUploads;
import rw.ulk.iokms.ingestion.application.IngestionJobView;
import rw.ulk.iokms.ingestion.application.IngestionQueries;
import rw.ulk.iokms.ingestion.application.UploadReceipt;
import rw.ulk.iokms.ingestion.domain.IngestionStatus;
import rw.ulk.iokms.ingestion.domain.StepName;
import rw.ulk.iokms.knowledge.domain.ItemId;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.NotFound;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;

@WebMvcTest(FileController.class)
@Import(SecurityConfig.class)
class FileControllerTest {

  private static final UUID ITEM = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000003");
  private static final UUID JOB = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000004");
  private static final UUID FILE = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000005");

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private FileUploads uploads;
  @MockitoBean private IngestionQueries queries;

  private static final MockMultipartFile PDF =
      new MockMultipartFile("file", "runbook.pdf", "application/pdf", "%PDF-1.7".getBytes());

  private static IngestionJobView job(IngestionStatus status) {
    Instant at = Instant.parse("2026-12-30T08:00:00Z");
    return new IngestionJobView(
        JOB, ITEM, "runbook.pdf", 48_213, status, StepName.EMBED, 1, 3, null, null, at, at);
  }

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "alice", "reader", "author");
  }

  @Test
  void anUploadAnswers202WithTheJobToFollow() throws Exception {
    when(uploads.upload(
            any(),
            eq(new ItemId(ITEM)),
            argThat(file -> file.name().equals("runbook.pdf") && file.size() == 8)))
        .thenReturn(new UploadReceipt(JOB, FILE, "runbook.pdf"));

    mvc.perform(as("alice", multipart("/api/items/" + ITEM + "/files").file(PDF)))
        .andExpect(status().isAccepted())
        .andExpect(header().string("Location", "/api/ingestions/" + JOB))
        .andExpect(jsonPath("$.jobId").value(JOB.toString()))
        .andExpect(jsonPath("$.fileId").value(FILE.toString()))
        .andExpect(jsonPath("$.fileName").value("runbook.pdf"));
  }

  @Test
  void aRefusedFileAnswers422OnTheFileField() throws Exception {
    when(uploads.upload(any(), any(), any()))
        .thenThrow(new InvalidFieldValues(List.of(new FieldError("file", "is empty"))));

    mvc.perform(as("alice", multipart("/api/items/" + ITEM + "/files").file(PDF)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("file"))
        .andExpect(jsonPath("$.details[0].reason").value("is empty"));
  }

  @Test
  void aFormWithoutAFileAnswers422() throws Exception {
    mvc.perform(as("alice", multipart("/api/items/" + ITEM + "/files")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("file"))
        .andExpect(jsonPath("$.details[0].reason").value("is missing"));
  }

  @Test
  void aJobAnswersInTheContractShape() throws Exception {
    when(queries.job(any(), eq(JOB))).thenReturn(job(IngestionStatus.RUNNING));

    mvc.perform(as("alice", get("/api/ingestions/" + JOB)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(JOB.toString()))
        .andExpect(jsonPath("$.itemId").value(ITEM.toString()))
        .andExpect(jsonPath("$.fileName").value("runbook.pdf"))
        .andExpect(jsonPath("$.sizeBytes").value(48_213))
        .andExpect(jsonPath("$.status").value("RUNNING"))
        .andExpect(jsonPath("$.step").value("EMBED"))
        .andExpect(jsonPath("$.attempts").value(1))
        .andExpect(jsonPath("$.maxAttempts").value(3))
        .andExpect(jsonPath("$.error").isEmpty())
        .andExpect(jsonPath("$.chunkCount").isEmpty())
        .andExpect(jsonPath("$.createdAt").value("2026-12-30T08:00:00Z"))
        .andExpect(jsonPath("$.updatedAt").value("2026-12-30T08:00:00Z"));
  }

  @Test
  void aHiddenJobAnswers404() throws Exception {
    when(queries.job(any(), eq(JOB))).thenThrow(new NotFound("Ingestion job " + JOB));

    mvc.perform(as("alice", get("/api/ingestions/" + JOB))).andExpect(status().isNotFound());
  }

  @Test
  void anItemsJobsAreListed() throws Exception {
    when(queries.forItem(any(), eq(new ItemId(ITEM))))
        .thenReturn(List.of(job(IngestionStatus.SUCCEEDED)));

    mvc.perform(as("alice", get("/api/items/" + ITEM + "/ingestions")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].status").value("SUCCEEDED"));
  }

  @Test
  void withoutATokenNothingIsStored() throws Exception {
    mvc.perform(multipart("/api/items/" + ITEM + "/files").file(PDF))
        .andExpect(status().isUnauthorized());
  }
}
