package com.skypath;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SkyPathApplication {

    public static void main(String[] args) {
        SpringApplication.run(SkyPathApplication.class, args);
    }
}
