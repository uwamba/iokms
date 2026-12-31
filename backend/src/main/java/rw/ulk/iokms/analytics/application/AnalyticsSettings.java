package rw.ulk.iokms.analytics.application;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param zone where days start and end when questions are counted per day
 */
@ConfigurationProperties("iokms.analytics")
public record AnalyticsSettings(@DefaultValue("Africa/Kigali") ZoneId zone) {}
