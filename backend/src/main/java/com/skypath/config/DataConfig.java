package com.skypath.config;

import com.skypath.data.FlightDataLoader;
import com.skypath.domain.FlightNetwork;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Loads the dataset once at startup; the resulting {@link FlightNetwork} is immutable and shared. */
@Configuration
public class DataConfig {

    @Bean
    public FlightNetwork flightNetwork(SkyPathProperties properties) {
        Path path = Path.of(properties.dataFile()).toAbsolutePath().normalize();
        try (InputStream in = Files.newInputStream(path)) {
            return new FlightDataLoader().load(in).network();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read flights dataset at " + path, e);
        }
    }
}
