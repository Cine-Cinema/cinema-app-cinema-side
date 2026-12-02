package com.cinemaapp.cinema;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Cine Cinema backend Spring Boot application.
 *
 * <p>This is the main class that starts the backend. {@link SpringBootApplication}
 * turns on auto-configuration, component scanning (for {@code @RestController},
 * {@code @Service}, {@code @Repository}, and {@code @Configuration} under
 * {@code com.cinemaapp.cinema}), and app setup.
 */
@SpringBootApplication
public class BackendApplication {

    /**
     * Boots the embedded web server and initializes the Spring application context.
     *
     * @param args optional command-line arguments passed when launching the JAR
     */
    public static void main(String[] args) {

        SpringApplication.run(BackendApplication.class, args);
    }

}
