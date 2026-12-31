package rw.ulk.iokms.analytics.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static rw.ulk.iokms.TestTokens.as;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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
import rw.ulk.iokms.analytics.application.AnalyticsQueries;
import rw.ulk.iokms.analytics.application.AnalyticsReport;
import rw.ulk.iokms.analytics.application.AnalyticsReport.DayCount;
import rw.ulk.iokms.analytics.application.AnalyticsReport.Outcomes;
import rw.ulk.iokms.analytics.application.AnalyticsReport.OverdueItem;
import rw.ulk.iokms.knowledge.domain.ItemStatus;
import rw.ulk.iokms.shared.adapter.in.web.SecurityConfig;
import rw.ulk.iokms.taxonomy.domain.FieldError;
import rw.ulk.iokms.taxonomy.domain.InvalidFieldValues;
import rw.ulk.iokms.trust.domain.TrustBadge;

@WebMvcTest(AnalyticsController.class)
@Import(SecurityConfig.class)
class AnalyticsControllerTest {

  private static final UUID ITEM = UUID.fromString("3f2a0c3e-0000-4000-8000-000000000051");

  @Autowired private MockMvc mvc;
  @MockitoBean private JwtDecoder decoder;
  @MockitoBean private AnalyticsQueries queries;

  @BeforeEach
  void setUp() {
    TestTokens.register(decoder, "gina", "reader", "admin");
  }

  @Test
  void theReportHasTheContractShape() throws Exception {
    when(queries.report(any(), eq(7)))
        .thenReturn(
            new AnalyticsReport(
                7,
                List.of(new DayCount(LocalDate.parse("2026-12-01"), 12)),
                new Outcomes(280, 31, 4),
                Map.of(ItemStatus.DUE_FOR_REVIEW, 2L),
                Map.of(TrustBadge.HIGH, 9L),
                List.of(
                    new OverdueItem(ITEM, "Mail", "Alice", LocalDate.parse("2026-08-20"), 131))));

    mvc.perform(as("gina", get("/api/analytics?days=7")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.periodDays").value(7))
        .andExpect(jsonPath("$.questionsPerDay[0].date").value("2026-12-01"))
        .andExpect(jsonPath("$.questionsPerDay[0].count").value(12))
        .andExpect(jsonPath("$.outcomes.answered").value(280))
        .andExpect(jsonPath("$.outcomes.nothingFound").value(31))
        .andExpect(jsonPath("$.outcomes.failed").value(4))
        .andExpect(jsonPath("$.itemsByStatus.DUE_FOR_REVIEW").value(2))
        .andExpect(jsonPath("$.trustBadges.HIGH").value(9))
        .andExpect(jsonPath("$.overdueItems[0].id").value(ITEM.toString()))
        .andExpect(jsonPath("$.overdueItems[0].ownerName").value("Alice"))
        .andExpect(jsonPath("$.overdueItems[0].dueSince").value("2026-08-20"))
        .andExpect(jsonPath("$.overdueItems[0].daysOverdue").value(131));
  }

  @Test
  void thePeriodDefaultsToThirtyDaysAndABadOneAnswers422() throws Exception {
    when(queries.report(any(), anyInt()))
        .thenThrow(
            new InvalidFieldValues(List.of(new FieldError("days", "must be between 1 and 365"))));

    mvc.perform(as("gina", get("/api/analytics?days=0")))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.details[0].field").value("days"));
    mvc.perform(get("/api/analytics")).andExpect(status().isUnauthorized());
  }
}
