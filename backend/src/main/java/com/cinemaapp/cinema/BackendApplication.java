package com.cinemaapp.cinema;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Cine Cinema backend Spring Boot application.
 *
 * <p>Cine Cinema backend එක ආරම්භ වන ප්‍රධාන Java class එක මෙයයි.
 * {@link SpringBootApplication} මඟින් auto-configuration, component scanning
 * ({@code com.cinemaapp.cinema} යටතේ ඇති {@code @RestController}, {@code @Service},
 * {@code @Repository}, {@code @Configuration}), සහ configuration පහසුකම් සක්‍රීය කරයි.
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
