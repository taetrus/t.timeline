package com.kk.timeline;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class TimelineApplication {

	@Value("${app.timezone:#{T(java.util.TimeZone).getDefault().getID()}}")
	private String timezone;

	public static void main(String[] args) {
		SpringApplication.run(TimelineApplication.class, args);
	}

	@PostConstruct
	public void init() {
		// Set timezone from config (defaults to system timezone if not specified)
		TimeZone tz = TimeZone.getTimeZone(timezone);
		TimeZone.setDefault(tz);
		System.out.println("Timeline Application started with timezone: " + tz.getID());
	}
}
