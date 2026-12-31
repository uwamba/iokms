package rw.ulk.iokms.analytics.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.ulk.iokms.access.application.SignedInUser;
import rw.ulk.iokms.analytics.application.AnalyticsQueries;
import rw.ulk.iokms.analytics.application.AnalyticsReport;

/** The analytics screen ({@code docs/api-contract.md}). */
@RestController
class AnalyticsController {

  private final AnalyticsQueries queries;

  AnalyticsController(AnalyticsQueries queries) {
    this.queries = queries;
  }

  @GetMapping("/api/analytics")
  AnalyticsReport report(SignedInUser user, @RequestParam(defaultValue = "30") int days) {
    return queries.report(user, days);
  }
}
