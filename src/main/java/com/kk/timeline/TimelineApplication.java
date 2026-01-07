package com.kk.timeline;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class TimelineApplication {

	public static void main(String[] args) {
		// Set default timezone to UTC before Spring context loads
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		SpringApplication.run(TimelineApplication.class, args);
	}

	@PostConstruct
	public void init() {
		// Ensure UTC timezone is set after context initialization
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
	}
}
