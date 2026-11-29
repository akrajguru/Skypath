package com.skypath.config;

import com.skypath.domain.FlightNetwork;
import com.skypath.search.ConnectionRules;
import com.skypath.search.ItinerarySearchService;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableCaching
public class SearchConfig {

    @Bean
    public ConnectionRules connectionRules(SkyPathProperties properties) {
        SkyPathProperties.ConnectionRulesProperties p = properties.connectionRules();
        return new ConnectionRules(p.minDomesticLayover(), p.minInternationalLayover(), p.maxLayover(), p.maxSegments());
    }

    @Bean
    public ItinerarySearchService itinerarySearchService(FlightNetwork network, ConnectionRules rules) {
        return new ItinerarySearchService(network, rules);
    }
}
