package com.shutterbox.storage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for Shutterbox, a distributed media storage and quota lifecycle service.
 */
@SpringBootApplication
@EnableScheduling
public class ShutterboxApplication {
    public static void main(String[] args) {
        SpringApplication.run(ShutterboxApplication.class, args);
    }
}
