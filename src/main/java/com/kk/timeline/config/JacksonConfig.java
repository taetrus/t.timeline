package com.kk.timeline.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.TimeZone;

/**
 * Jackson configuration to ensure consistent UTC timezone serialization.
 * This ensures that all Instant values are serialized in UTC format (Z suffix)
 * regardless of the JVM's default timezone.
 */
@Configuration
public class JacksonConfig {

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();

        // Register Java 8 time module for proper Instant serialization
        mapper.registerModule(new JavaTimeModule());

        // Write dates as ISO-8601 strings, not timestamps
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // Force UTC timezone for all date/time serialization
        mapper.setTimeZone(TimeZone.getTimeZone("UTC"));

        return mapper;
    }
}
