package com.skypath.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "skypath")
public record SkyPathProperties(String dataFile, List<String> corsAllowedOrigins, ConnectionRulesProperties connectionRules) {

    public record ConnectionRulesProperties(
            Duration minDomesticLayover,
            Duration minInternationalLayover,
            Duration maxLayover,
            int maxSegments) {
    }
}
