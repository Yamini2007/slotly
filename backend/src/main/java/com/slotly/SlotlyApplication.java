package com.slotly;

import jakarta.annotation.PostConstruct;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Slotly appointment booking backend.
 */
@SpringBootApplication
public class SlotlyApplication {

    public static void main(String[] args) {
        SpringApplication.run(SlotlyApplication.class, args);
    }

    /**
     * Force the JVM default time zone to UTC so all timestamps are handled consistently.
     */
    @PostConstruct
    void initUtcTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }
}
