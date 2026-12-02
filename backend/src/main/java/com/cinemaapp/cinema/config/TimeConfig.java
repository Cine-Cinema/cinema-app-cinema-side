package com.cinemaapp.cinema.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Configuration class that provides a {@link Clock} bean using the cinema time zone (Asia/Colombo).
 *
 * <p>By using {@code LocalDateTime.now(clock)} in services:
 * <ul>
 *   <li>We always get Sri Lanka time, even if the server timezone is UTC or another zone.</li>
 *   <li>Unit tests can pass a fixed clock to test midnight-crossing and expired showtimes.</li>
 * </ul>
 */
@Configuration
public class TimeConfig {

    /** Official time zone used by the cinema. */
    public static final ZoneId CINEMA_TIME_ZONE = ZoneId.of("Asia/Colombo");

    /**
     * Creates the system {@link Clock} bean for the Asia/Colombo time zone.
     *
     * @return Asia/Colombo system clock
     */
    @Bean
    public Clock cinemaClock() {
        return Clock.system(CINEMA_TIME_ZONE);
    }
}
