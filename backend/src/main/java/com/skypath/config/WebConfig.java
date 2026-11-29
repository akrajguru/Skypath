package com.skypath.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** CORS for running the Vite dev server against a locally started backend. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final SkyPathProperties properties;

    public WebConfig(SkyPathProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(properties.corsAllowedOrigins().toArray(String[]::new))
                .allowedMethods("GET");
    }
}
