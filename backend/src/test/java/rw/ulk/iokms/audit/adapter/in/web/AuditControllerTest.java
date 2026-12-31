package rw.ulk.iokms.audit.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import rw.ulk.iokms.TestTokens;
import rw.ulk.iokms.audit.application.AuditEventView;
import rw.ulk.iokms.audit.application.AuditPage;
import rw.ulk.iokms.audit.application.AuditQueries;
import rw.ulk.iokms.audit.domain.BreakReason;
import rw.ulk.iokms.audit.domain.ChainCheck;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.shared.domain.Forbidden;

@WebMvcTest(AuditController.class)
@Import(SecurityConfig.class)
class AuditControllerTest {

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private AuditQueries queries;

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "gina", "reader", "admin");
  }

  @Test
  void aPageOfEntriesHasTheContractShape() throws Exception {
    when(queries.entries(any(), eq("ITEM_MARKED_DUE"), eq(1), eq(20)))
        .thenReturn(
            new AuditPage(
                List.of(
                    new AuditEventView(
                        42,
                        Instant.parse("2026-12-31T00:00:05Z"),
                        "system",
                        null,
                        "ITEM_MARKED_DUE",
                        "item:7",
                        "")),
                43));

    mvc.perform(as("gina", get("/api/audit?action=ITEM_MARKED_DUE&page=1&size=20")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(43))
        .andExpect(jsonPath("$.events[0].sequence").value(42))
        .andExpect(jsonPath("$.events[0].occurredAt").value("2026-12-31T00:00:05Z"))
        .andExpect(jsonPath("$.events[0].actor").value("system"))
        .andExpect(jsonPath("$.events[0].actorName").isEmpty())
        .andExpect(jsonPath("$.events[0].action").value("ITEM_MARKED_DUE"))
        .andExpect(jsonPath("$.events[0].subject").value("item:7"))
        .andExpect(jsonPath("$.events[0].requestId").value(""));
  }

  @Test
  void theDefaultsAreTheFirstPageOfFifty() throws Exception {
    when(queries.entries(any(), eq(null), eq(0), eq(50))).thenReturn(new AuditPage(List.of(), 0));

    mvc.perform(as("gina", get("/api/audit"))).andExpect(jsonPath("$.total").value(0));
  }

  @Test
  void anIntactChainHasNoBreak() throws Exception {
    when(queries.check(any())).thenReturn(ChainCheck.intact(120));

    mvc.perform(as("gina", get("/api/audit/check")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.eventsChecked").value(120))
        .andExpect(jsonPath("$.intact").value(true))
        .andExpect(jsonPath("$.firstBreakAt").value(0))
        .andExpect(jsonPath("$.reason").isEmpty());
  }

  @Test
  void aBrokenChainNamesWhereAndWhy() throws Exception {
    when(queries.check(any())).thenReturn(ChainCheck.brokenAt(7, 7, BreakReason.BROKEN_LINK));

    mvc.perform(as("gina", get("/api/audit/check")))
        .andExpect(jsonPath("$.intact").value(false))
        .andExpect(jsonPath("$.firstBreakAt").value(7))
        .andExpect(jsonPath("$.reason").value("BROKEN_LINK"));
  }

  @Test
  void aNonAdminAnswers403() throws Exception {
    when(queries.check(any())).thenThrow(new Forbidden("Only administrators can do this"));

    mvc.perform(as("gina", get("/api/audit/check"))).andExpect(status().isForbidden());
  }
}
