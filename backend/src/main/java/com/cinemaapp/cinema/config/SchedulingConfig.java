package com.cinemaapp.cinema.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configuration class that turns on Spring Scheduling ({@code @Scheduled}).
 *
 * <p>Uses {@link ConditionalOnProperty} so background schedulers can be turned off
 * (for example, in isolated tests) by setting {@code app.scheduling.enabled=false}.
 * Scheduling is enabled by default ({@code matchIfMissing = true}).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "app.scheduling.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class SchedulingConfig {
}
